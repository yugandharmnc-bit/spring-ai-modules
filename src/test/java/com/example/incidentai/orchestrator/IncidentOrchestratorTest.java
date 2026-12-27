package com.example.incidentai.orchestrator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.example.incidentai.agent.DatabaseAnalysisAgent;
import com.example.incidentai.agent.KnowledgeAgent;
import com.example.incidentai.agent.LogAnalysisAgent;
import com.example.incidentai.agent.SupervisorAgent;
import com.example.incidentai.agent.ValidationAgent;
import com.example.incidentai.config.AgentProperties;
import com.example.incidentai.exception.AgentTimeoutException;
import com.example.incidentai.model.agent.DatabaseFindings;
import com.example.incidentai.model.agent.IncidentReport;
import com.example.incidentai.model.agent.KnowledgeFindings;
import com.example.incidentai.model.agent.LogFindings;
import com.example.incidentai.model.agent.SupervisorPlan;
import com.example.incidentai.model.agent.ValidationResult;
import com.example.incidentai.model.request.Environment;
import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.request.Severity;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class IncidentOrchestratorTest {
    private final SupervisorAgent supervisor = mock(SupervisorAgent.class);
    private final LogAnalysisAgent logAgent = mock(LogAnalysisAgent.class);
    private final DatabaseAnalysisAgent databaseAgent = mock(DatabaseAnalysisAgent.class);
    private final KnowledgeAgent knowledgeAgent = mock(KnowledgeAgent.class);
    private final ValidationAgent validationAgent = mock(ValidationAgent.class);
    private final AgentProperties properties = new AgentProperties();
    private ExecutorService executor;
    private IncidentOrchestrator orchestrator;
    private final IncidentRequest incident = new IncidentRequest("INC-7", "checkout", Environment.QA,
            Severity.SEV2, "HTTP 500 responses", "stack trace", "SQL timeout");
    private final SupervisorPlan plan = new SupervisorPlan("availability", List.of("timeouts"), List.of());

    @BeforeEach
    void setUp() {
        properties.getRetry().setMaxAttempts(1);
        properties.setTimeout(Duration.ofSeconds(2));
        executor = Executors.newFixedThreadPool(3);
        orchestrator = new IncidentOrchestrator(supervisor, logAgent, databaseAgent, knowledgeAgent,
                validationAgent, new AgentRunner(properties), executor, properties);
        when(supervisor.triage(any())).thenReturn(plan);
        when(validationAgent.validate(any())).thenReturn(new ValidationResult(true, List.of(), List.of(), List.of(), List.of()));
        when(supervisor.createReport(any())).thenReturn(report());
    }

    @AfterEach
    void tearDown() { executor.shutdownNow(); }

    @Test
    void runsThreeSpecialistsInParallelAndBuildsReport() throws Exception {
        CountDownLatch specialistsEntered = new CountDownLatch(3);
        when(logAgent.analyze(any())).thenAnswer(invocation -> { specialistsEntered.countDown(); specialistsEntered.await(1, TimeUnit.SECONDS); return logFindings(); });
        when(databaseAgent.analyze(any())).thenAnswer(invocation -> { specialistsEntered.countDown(); specialistsEntered.await(1, TimeUnit.SECONDS); return databaseFindings(); });
        when(knowledgeAgent.analyze(any())).thenAnswer(invocation -> { specialistsEntered.countDown(); specialistsEntered.await(1, TimeUnit.SECONDS); return knowledgeFindings(); });

        var result = orchestrator.analyze(incident, "corr-7");

        assertEquals(0, specialistsEntered.getCount());
        assertEquals("INC-7", result.report().incidentId());
        assertEquals(6, result.agentExecutions().size());
        assertTrue(result.agentExecutions().stream().allMatch(run -> "SUCCEEDED".equals(run.status())));
    }

    @Test
    void failedSpecialistIsRecordedAndPassedToValidation() {
        when(logAgent.analyze(any())).thenThrow(new IllegalArgumentException("invalid model output"));
        when(databaseAgent.analyze(any())).thenReturn(databaseFindings());
        when(knowledgeAgent.analyze(any())).thenReturn(knowledgeFindings());
        when(validationAgent.validate(any())).thenReturn(new ValidationResult(false, List.of(),
                List.of("Log-analysis findings unavailable."), List.of(), List.of()));

        var result = orchestrator.analyze(incident, "corr-failed");

        assertTrue(result.agentExecutions().stream().anyMatch(run -> run.agent().equals("log-analysis") && run.status().equals("FAILED")));
        assertFalse(result.report().validationResult().valid());
    }

    @Test
    void timesOutSpecialistStageAndDoesNotReturnPartialSuccess() {
        properties.setTimeout(Duration.ofMillis(40));
        when(logAgent.analyze(any())).thenAnswer(invocation -> { Thread.sleep(500); return logFindings(); });
        when(databaseAgent.analyze(any())).thenAnswer(invocation -> { Thread.sleep(500); return databaseFindings(); });
        when(knowledgeAgent.analyze(any())).thenAnswer(invocation -> { Thread.sleep(500); return knowledgeFindings(); });

        assertThrows(AgentTimeoutException.class, () -> orchestrator.analyze(incident, "corr-timeout"));
    }

    private LogFindings logFindings() { return new LogFindings(List.of("HTTP 500"), List.of(), List.of(), List.of("HTTP 500"), 0.8); }
    private DatabaseFindings databaseFindings() { return new DatabaseFindings(List.of("SQL timeout"), List.of(), List.of("SQL timeout"), 0.7); }
    private KnowledgeFindings knowledgeFindings() { return new KnowledgeFindings(List.of(), List.of(), List.of(), List.of()); }
    private IncidentReport report() {
        return new IncidentReport("unused", "Incident summary", null, null, null,
                new ValidationResult(true, List.of(), List.of(), List.of(), List.of()),
                "Possible timeout issue", List.of(), List.of(), List.of(), 0.5);
    }
}
