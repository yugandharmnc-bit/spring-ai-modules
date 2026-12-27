package com.example.incidentai.model.agent;

import java.util.List;

public record SupervisorPlan(String classification, List<String> focusAreas, List<String> initialQuestions) {
    public SupervisorPlan {
        classification = classification == null ? "unclassified" : classification;
        focusAreas = clean(focusAreas);
        initialQuestions = clean(initialQuestions);
    }

    private static List<String> clean(List<String> values) {
        return values == null ? List.of() : values.stream().filter(value -> value != null && !value.isBlank()).limit(12).toList();
    }
}
