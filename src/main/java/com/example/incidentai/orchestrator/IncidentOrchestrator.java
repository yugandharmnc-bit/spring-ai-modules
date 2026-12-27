package com.example.incidentai.orchestrator;

import com.example.incidentai.agent.DatabaseAnalysisAgent;
import com.example.incidentai.agent.KnowledgeAgent;
import com.example.incidentai.agent.LogAnalysisAgent;
import com.example.incidentai.agent.SupervisorAgent;
import com.example.incidentai.agent.ValidationAgent;
import com.example.incidentai.config.AgentProperties;
import com.example.incidentai.exception.AgentTimeoutException;
import com.example.incidentai.exception.IncidentAnalysisException;
import com.example.incidentai.model.agent.DatabaseFindings;
import com.example.incidentai.model.agent.IncidentReport;
import com.example.incidentai.model.agent.KnowledgeFindings;
import com.example.incidentai.model.agent.LogFindings;
import com.example.incidentai.model.agent.SpecialistInput;
import com.example.incidentai.model.agent.SupervisorPlan;
import com.example.incidentai.model.agent.SupervisorReportInput;
import com.example.incidentai.model.agent.ValidationInput;
import com.example.incidentai.model.agent.ValidationResult;
import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.response.AgentExecution;
import com.example.incidentai.model.response.IncidentAnalysisResult;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service
public class IncidentOrchestrator {
    private static final Logger log = LoggerFactory.getLogger(IncidentOrchestrator.class);
    private final SupervisorAgent supervisorAgent;
    private final LogAnalysisAgent logAgent;
    private final DatabaseAnalysisAgent databaseAgent;
    private final KnowledgeAgent knowledgeAgent;
    private final ValidationAgent validationAgent;
    private final AgentRunner agentRunner;
    private final Executor agentExecutor;
    private final AgentProperties properties;

    public IncidentOrchestrator(SupervisorAgent supervisorAgent, LogAnalysisAgent logAgent,
                                DatabaseAnalysisAgent databaseAgent, KnowledgeAgent knowledgeAgent,
                                ValidationAgent validationAgent, AgentRunner agentRunner,
                                @Qualifier("agentExecutor") Executor agentExecutor, AgentProperties properties) {
        this.supervisorAgent = supervisorAgent;
        this.logAgent = logAgent;
        this.databaseAgent = databaseAgent;
        this.knowledgeAgent = knowledgeAgent;
        this.validationAgent = validationAgent;
        this.agentRunner = agentRunner;
        this.agentExecutor = agentExecutor;
        this.properties = properties;
    }

    public IncidentAnalysisResult analyze(IncidentRequest incident, String correlationId) {
        long started = System.nanoTime();
        List<AgentExecution> executions = new ArrayList<>();
        SupervisorPlan plan = required("supervisor-triage", () -> supervisorAgent.triage(incident), executions);
        SpecialistInput specialistInput = new SpecialistInput(incident, plan);

        CompletableFuture<AgentOutcome<LogFindings>> logs = submit("log-analysis", () -> logAgent.analyze(specialistInput));
        CompletableFuture<AgentOutcome<DatabaseFindings>> database = submit("database-analysis", () -> databaseAgent.analyze(specialistInput));
        CompletableFuture<AgentOutcome<KnowledgeFindings>> knowledge = submit("knowledge-analysis", () -> knowledgeAgent.analyze(specialistInput));
        List<AgentOutcome<?>> specialistResults;
        try {
            CompletableFuture.allOf(logs, database, knowledge).get(properties.getTimeout().toMillis(), TimeUnit.MILLISECONDS);
            specialistResults = List.of(logs.join(), database.join(), knowledge.join());
        } catch (TimeoutException exception) {
            addTimeoutIfNeeded("log-analysis", logs, executions);
            addTimeoutIfNeeded("database-analysis", database, executions);
            addTimeoutIfNeeded("knowledge-analysis", knowledge, executions);
            logs.cancel(true);
            database.cancel(true);
            knowledge.cancel(true);
            log.warn("Specialist stage timed out incidentId={} timeoutMs={}", incident.incidentId(), properties.getTimeout().toMillis());
            throw new AgentTimeoutException("Specialist analysis timed out.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IncidentAnalysisException("Incident analysis was interrupted.", exception);
        } catch (ExecutionException exception) {
            throw new IncidentAnalysisException("A specialist execution failed unexpectedly.", exception.getCause());
        }

        AgentOutcome<LogFindings> logResult = logs.join();
        AgentOutcome<DatabaseFindings> databaseResult = database.join();
        AgentOutcome<KnowledgeFindings> knowledgeResult = knowledge.join();
        specialistResults.forEach(outcome -> executions.add(outcome.execution()));

        ValidationInput validationInput = new ValidationInput(incident, plan, logResult.value(),
                databaseResult.value(), knowledgeResult.value(), specialistResults.stream().map(AgentOutcome::execution).toList());
        ValidationResult validation = required("validation", () -> validationAgent.validate(validationInput), executions);

        SupervisorReportInput reportInput = new SupervisorReportInput(incident, plan, logResult.value(),
                databaseResult.value(), knowledgeResult.value(), validation, List.copyOf(executions));
        IncidentReport generated = required("supervisor-report", () -> supervisorAgent.createReport(reportInput), executions);
        IncidentReport report = normalizeReport(incident.incidentId(), generated, validation, logResult.value(),
                databaseResult.value(), knowledgeResult.value());

        long elapsedMs = elapsedMs(started);
        log.info("Incident analysis completed incidentId={} correlationId={} durationMs={} failedAgents={}",
                incident.incidentId(), correlationId, elapsedMs,
                executions.stream().filter(item -> !"SUCCEEDED".equals(item.status())).count());
        return new IncidentAnalysisResult(correlationId, Instant.now(), elapsedMs, report, List.copyOf(executions));
    }

    private <T> CompletableFuture<AgentOutcome<T>> submit(String name, Supplier<T> action) {
        return CompletableFuture.supplyAsync(() -> agentRunner.run(name, action), agentExecutor);
    }

    private <T> T required(String name, Supplier<T> action, List<AgentExecution> executions) {
        CompletableFuture<AgentOutcome<T>> future = submit(name, action);
        AgentOutcome<T> outcome;
        try {
            outcome = future.get(properties.getTimeout().toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException exception) {
            future.cancel(true);
            executions.add(new AgentExecution(name, "TIMEOUT", properties.getTimeout().toMillis(), 0, "Agent timed out."));
            throw new AgentTimeoutException(name + " timed out.", exception);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new IncidentAnalysisException(name + " was interrupted.", exception);
        } catch (ExecutionException exception) {
            throw new IncidentAnalysisException(name + " failed unexpectedly.", exception.getCause());
        }
        executions.add(outcome.execution());
        if (!outcome.succeeded()) throw new IncidentAnalysisException(name + " did not complete successfully.");
        return outcome.value();
    }

    private void addTimeoutIfNeeded(String name, CompletableFuture<? extends AgentOutcome<?>> future,
                                    List<AgentExecution> executions) {
        if (future.isDone() && !future.isCancelled() && !future.isCompletedExceptionally()) {
            AgentOutcome<?> outcome = future.getNow(null);
            if (outcome != null) executions.add(outcome.execution());
        } else {
            executions.add(new AgentExecution(name, "TIMEOUT", properties.getTimeout().toMillis(), 0, "Agent timed out."));
        }
    }

    private IncidentReport normalizeReport(String incidentId, IncidentReport generated, ValidationResult validation,
                                           LogFindings logs, DatabaseFindings database, KnowledgeFindings knowledge) {
        return new IncidentReport(incidentId, generated.summary(),
                logs == null ? emptyLogs() : logs,
                database == null ? emptyDatabase() : database,
                knowledge == null ? emptyKnowledge() : knowledge,
                validation,
                generated.probableRootCause(), generated.remediationSteps(), generated.preventiveActions(),
                generated.unresolvedQuestions(), generated.overallConfidence());
    }

    private LogFindings emptyLogs() { return new LogFindings(List.of(), List.of(), List.of(), List.of(), 0); }
    private DatabaseFindings emptyDatabase() { return new DatabaseFindings(List.of(), List.of(), List.of(), 0); }
    private KnowledgeFindings emptyKnowledge() { return new KnowledgeFindings(List.of(), List.of(), List.of(), List.of()); }
    private long elapsedMs(long started) { return (System.nanoTime() - started) / 1_000_000; }
}
