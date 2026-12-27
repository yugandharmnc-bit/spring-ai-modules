package com.example.incidentai.model.agent;

import java.util.List;

public record IncidentReport(
        String incidentId,
        String summary,
        LogFindings logFindings,
        DatabaseFindings databaseFindings,
        KnowledgeFindings knowledgeFindings,
        ValidationResult validationResult,
        String probableRootCause,
        List<String> remediationSteps,
        List<String> preventiveActions,
        List<String> unresolvedQuestions,
        double overallConfidence) {
    public IncidentReport {
        incidentId = incidentId == null ? "unknown" : incidentId;
        summary = summary == null ? "Analysis unavailable." : summary;
        probableRootCause = probableRootCause == null ? "Undetermined" : probableRootCause;
        remediationSteps = clean(remediationSteps);
        preventiveActions = clean(preventiveActions);
        unresolvedQuestions = clean(unresolvedQuestions);
        overallConfidence = Double.isFinite(overallConfidence) ? Math.max(0, Math.min(1, overallConfidence)) : 0;
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(20).toList();
    }
}
