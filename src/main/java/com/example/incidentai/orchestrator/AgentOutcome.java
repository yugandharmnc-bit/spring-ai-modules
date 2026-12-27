package com.example.incidentai.orchestrator;

import com.example.incidentai.model.response.AgentExecution;

public record AgentOutcome<T>(T value, AgentExecution execution) {
    public boolean succeeded() { return value != null && "SUCCEEDED".equals(execution.status()); }
}
