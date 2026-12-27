package com.example.incidentai.agent;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import com.example.incidentai.config.KnowledgeProperties;
import com.example.incidentai.model.agent.DatabaseFindings;
import com.example.incidentai.model.agent.IncidentReport;
import com.example.incidentai.model.agent.KnowledgeFindings;
import com.example.incidentai.model.agent.LogFindings;
import com.example.incidentai.model.agent.RetrievedDocument;
import com.example.incidentai.model.agent.SpecialistInput;
import com.example.incidentai.model.agent.SupervisorPlan;
import com.example.incidentai.model.agent.SupervisorReportInput;
import com.example.incidentai.model.agent.ValidationInput;
import com.example.incidentai.model.agent.ValidationResult;
import com.example.incidentai.model.request.Environment;
import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.request.Severity;
import com.example.incidentai.model.response.AgentExecution;
import tools.jackson.databind.ObjectMapper;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;

class AgentsTest {
    private final PromptCatalog prompts = new PromptCatalog();
    private final AgentInputSerializer serializer = new AgentInputSerializer(new ObjectMapper());
    private final IncidentRequest incident = new IncidentRequest("INC-42", "checkout", Environment.PROD,
            Severity.SEV2, "Checkout requests fail with timeouts", "timeout", "connection timeout");
    private final SpecialistInput specialistInput = new SpecialistInput(incident,
            new SupervisorPlan("database connectivity", List.of("pool", "timeouts"), List.of()));

    @Test
    void logAgentMapsStructuredModelResult() {
        StructuredAgentClient client = mock(StructuredAgentClient.class);
        LogFindings expected = new LogFindings(List.of("SocketTimeoutException"), List.of("Repeated timeouts"),
                List.of("Upstream is slow"), List.of("request timed out"), 0.8);
        doReturn(expected).when(client).generate(anyString(), anyString(), eq(LogFindings.class));

        LogFindings actual = new LogAnalysisAgent(client, prompts, serializer).analyze(specialistInput);

        assertEquals(expected, actual);
    }

    @Test
    void databaseAgentMapsStructuredModelResult() {
        StructuredAgentClient client = mock(StructuredAgentClient.class);
        DatabaseFindings expected = new DatabaseFindings(List.of("pool wait"), List.of("pool saturation"), List.of("connection timeout"), 0.7);
        doReturn(expected).when(client).generate(anyString(), anyString(), eq(DatabaseFindings.class));

        assertEquals(expected, new DatabaseAnalysisAgent(client, prompts, serializer).analyze(specialistInput));
    }

    @Test
    void supervisorProducesTypedTriageAndReport() {
        StructuredAgentClient client = mock(StructuredAgentClient.class);
        SupervisorPlan plan = new SupervisorPlan("availability", List.of("timeouts"), List.of("When did this start?"));
        IncidentReport report = new IncidentReport("INC-42", "Checkout latency is elevated.", null, null, null,
                null, "Possible database pool saturation", List.of("Review pool metrics"), List.of(), List.of(), 0.6);
        doReturn(plan).when(client).generate(anyString(), anyString(), eq(SupervisorPlan.class));
        doReturn(report).when(client).generate(anyString(), anyString(), eq(IncidentReport.class));
        SupervisorAgent agent = new SupervisorAgent(client, prompts, serializer);

        assertEquals(plan, agent.triage(incident));
        assertEquals(report, agent.createReport(new SupervisorReportInput(incident, plan, null, null, null, null, List.of())));
    }

    @Test
    void knowledgeAgentAddsActualRetrievedSourceAndSkipsModelWhenNoDocuments() {
        StructuredAgentClient client = mock(StructuredAgentClient.class);
        VectorStore vectorStore = mock(VectorStore.class);
        when(vectorStore.similaritySearch(org.mockito.ArgumentMatchers.any(SearchRequest.class)))
                .thenReturn(List.of(new Document("Pool wait time is a leading indicator.",
                        Map.of("sourceDocument", "db-runbook.txt", "page", 2, "chunkIndex", 4))));
        KnowledgeFindings modelOutput = new KnowledgeFindings(List.of("Check wait time metrics"),
                List.of(new RetrievedDocument("made-up.txt", "", "", 0)), List.of("Wait time evidence."), List.of());
        doReturn(modelOutput).when(client).generate(anyString(), anyString(), eq(KnowledgeFindings.class));
        KnowledgeAgent agent = new KnowledgeAgent(vectorStore, client, prompts, serializer, new KnowledgeProperties());

        KnowledgeFindings findings = agent.analyze(specialistInput);
        assertEquals("db-runbook.txt", findings.retrievedDocuments().getFirst().sourceDocument());
        assertEquals("page=2, chunk=4", findings.retrievedDocuments().getFirst().reference());

        when(vectorStore.similaritySearch(org.mockito.ArgumentMatchers.any(SearchRequest.class))).thenReturn(List.of());
        KnowledgeFindings empty = agent.analyze(specialistInput);
        assertTrue(empty.recommendations().isEmpty());
        org.mockito.Mockito.verify(client, org.mockito.Mockito.times(1))
                .generate(anyString(), anyString(), eq(KnowledgeFindings.class));
    }

    @Test
    void validationAgentAppliesDeterministicPolicy() {
        StructuredAgentClient client = mock(StructuredAgentClient.class);
        doReturn(new ValidationResult(true, List.of(), List.of(), List.of(), List.of()))
                .when(client).generate(anyString(), anyString(), eq(ValidationResult.class));
        ValidationAgent agent = new ValidationAgent(client, prompts, serializer, new IncidentValidationPolicy());
        ValidationInput input = new ValidationInput(incident, specialistInput.plan(), null, null, null,
                List.of(new AgentExecution("log-analysis", "FAILED", 5, 1, "failed")));

        ValidationResult result = agent.validate(input);
        assertFalse(result.valid());
        assertTrue(result.unsupportedClaims().getFirst().contains("did not complete"));
    }
}
