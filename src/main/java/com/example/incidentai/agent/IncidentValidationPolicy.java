package com.example.incidentai.agent;

import com.example.incidentai.model.agent.ValidationInput;
import com.example.incidentai.model.agent.ValidationResult;
import com.example.incidentai.model.request.Environment;
import com.example.incidentai.model.request.Severity;
import java.util.ArrayList;
import java.util.List;
import org.springframework.stereotype.Component;

@Component
public class IncidentValidationPolicy {

    public ValidationResult enforce(ValidationInput input, ValidationResult modelResult) {
        List<String> contradictions = new ArrayList<>(modelResult.contradictions());
        List<String> unsupported = new ArrayList<>(modelResult.unsupportedClaims());
        List<String> risks = new ArrayList<>(modelResult.risks());
        List<String> recommendations = new ArrayList<>(modelResult.recommendations());

        input.specialistExecutions().stream()
                .filter(run -> !"SUCCEEDED".equals(run.status()))
                .forEach(run -> unsupported.add(run.agent() + " did not complete successfully; findings are incomplete."));

        if (input.logFindings() != null && !input.logFindings().possibleCauses().isEmpty()
                && input.logFindings().evidence().isEmpty()) {
            unsupported.add("Log-analysis possible causes have no supporting evidence excerpts.");
        }
        if (input.databaseFindings() != null && !input.databaseFindings().possibleCauses().isEmpty()
                && input.databaseFindings().evidence().isEmpty()) {
            unsupported.add("Database possible causes have no supporting evidence excerpts.");
        }
        if (input.knowledgeFindings() != null && !input.knowledgeFindings().recommendations().isEmpty()
                && input.knowledgeFindings().retrievedDocuments().isEmpty()) {
            unsupported.add("Knowledge recommendations have no retrieved source documents.");
        }

        if (input.incident().environment() == Environment.PROD || input.incident().severity() == Severity.SEV1) {
            risks.add("Production or SEV1 remediation requires approval and execution by an authorized human operator.");
            recommendations.add("Review every operational action with the incident commander before execution.");
        }

        return new ValidationResult(modelResult.valid() && contradictions.isEmpty() && unsupported.isEmpty() && risks.isEmpty(),
                distinct(contradictions), distinct(unsupported), distinct(risks), distinct(recommendations));
    }

    private List<String> distinct(List<String> values) {
        return values.stream().filter(value -> value != null && !value.isBlank()).distinct().limit(30).toList();
    }
}
