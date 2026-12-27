package com.example.incidentai.model.agent;

import java.util.List;

public record DatabaseFindings(List<String> issues, List<String> possibleCauses,
                               List<String> evidence, double confidence) {
    public DatabaseFindings {
        issues = clean(issues);
        possibleCauses = clean(possibleCauses);
        evidence = clean(evidence);
        confidence = Double.isFinite(confidence) ? Math.max(0, Math.min(1, confidence)) : 0;
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(20).toList();
    }
}
