package com.example.incidentai.model.response;

public record AgentExecution(String agent, String status, long durationMs, int attempts, String error) {
}
