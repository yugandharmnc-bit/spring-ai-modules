package com.example.incidentai.agent;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import com.example.incidentai.model.agent.DatabaseFindings;
import com.example.incidentai.model.agent.KnowledgeFindings;
import com.example.incidentai.model.agent.LogFindings;
import com.example.incidentai.model.agent.SupervisorPlan;
import com.example.incidentai.model.agent.ValidationInput;
import com.example.incidentai.model.agent.ValidationResult;
import com.example.incidentai.model.request.Environment;
import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.request.Severity;
import com.example.incidentai.model.response.AgentExecution;
import java.util.List;
import org.junit.jupiter.api.Test;

class IncidentValidationPolicyTest {
    private final IncidentValidationPolicy policy = new IncidentValidationPolicy();

    @Test
    void flagsMissingEvidenceAndFailedAgent() {
        IncidentRequest incident = incident(Environment.QA, Severity.SEV2);
        ValidationInput input = new ValidationInput(incident, new SupervisorPlan("database", List.of(), List.of()),
                new LogFindings(List.of(), List.of(), List.of("possible pool starvation"), List.of(), 0.4),
                null, new KnowledgeFindings(List.of("increase pool size"), List.of(), List.of(), List.of()),
                List.of(new AgentExecution("database-analysis", "FAILED", 20, 1, "failed")));

        ValidationResult result = policy.enforce(input, new ValidationResult(true, List.of(), List.of(), List.of(), List.of()));

        assertFalse(result.valid());
        assertTrue(result.unsupportedClaims().stream().anyMatch(value -> value.contains("no supporting evidence")));
        assertTrue(result.unsupportedClaims().stream().anyMatch(value -> value.contains("did not complete")));
        assertTrue(result.unsupportedClaims().stream().anyMatch(value -> value.contains("no retrieved source")));
    }

    @Test
    void requiresHumanReviewForProductionAndSevOne() {
        ValidationInput input = new ValidationInput(incident(Environment.PROD, Severity.SEV1),
                new SupervisorPlan("outage", List.of(), List.of()), null, null, null, List.of());
        ValidationResult result = policy.enforce(input, new ValidationResult(true, List.of(), List.of(), List.of(), List.of()));

        assertFalse(result.valid());
        assertTrue(result.risks().stream().anyMatch(value -> value.contains("human operator")));
        assertTrue(result.recommendations().stream().anyMatch(value -> value.contains("incident commander")));
    }

    private IncidentRequest incident(Environment environment, Severity severity) {
        return new IncidentRequest("INC-1", "orders", environment, severity, "Requests are failing", "", "");
    }
}
