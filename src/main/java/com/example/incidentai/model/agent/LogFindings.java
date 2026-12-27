package com.example.incidentai.model.agent;

import java.util.List;

public record LogFindings(List<String> errors, List<String> patterns, List<String> possibleCauses,
                          List<String> evidence, double confidence) {
    public LogFindings {
        errors = clean(errors);
        patterns = clean(patterns);
        possibleCauses = clean(possibleCauses);
        evidence = clean(evidence);
        confidence = clamp(confidence);
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(20).toList();
    }

    private static double clamp(double value) {
        return Double.isFinite(value) ? Math.max(0, Math.min(1, value)) : 0;
    }
}
