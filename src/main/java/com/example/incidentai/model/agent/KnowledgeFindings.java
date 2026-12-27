package com.example.incidentai.model.agent;

import java.util.List;

public record KnowledgeFindings(List<String> recommendations, List<RetrievedDocument> retrievedDocuments,
                                List<String> supportingEvidence, List<String> generalModelContext) {
    public KnowledgeFindings {
        recommendations = clean(recommendations);
        retrievedDocuments = retrievedDocuments == null ? List.of() : retrievedDocuments.stream().filter(value -> value != null).limit(10).toList();
        supportingEvidence = clean(supportingEvidence);
        generalModelContext = clean(generalModelContext);
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(20).toList();
    }
}
