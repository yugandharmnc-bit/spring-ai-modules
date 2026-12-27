package com.example.incidentai.model.agent;

import java.util.List;

public record ValidationResult(boolean valid, List<String> contradictions, List<String> unsupportedClaims,
                               List<String> risks, List<String> recommendations) {
    public ValidationResult {
        contradictions = clean(contradictions);
        unsupportedClaims = clean(unsupportedClaims);
        risks = clean(risks);
        recommendations = clean(recommendations);
        if (!contradictions.isEmpty() || !unsupportedClaims.isEmpty() || !risks.isEmpty()) {
            valid = false;
        }
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(20).toList();
    }
}
