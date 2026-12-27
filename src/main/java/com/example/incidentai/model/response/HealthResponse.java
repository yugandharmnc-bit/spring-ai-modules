package com.example.incidentai.model.response;

import java.time.Instant;
import java.util.Map;

public record HealthResponse(String status, Instant checkedAt, Map<String, String> components) {
}
