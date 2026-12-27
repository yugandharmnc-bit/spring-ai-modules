package com.example.incidentai.model.response;

import com.example.incidentai.model.agent.IncidentReport;
import java.time.Instant;
import java.util.List;

public record IncidentAnalysisResult(String correlationId, Instant analyzedAt, long durationMs,
                                     IncidentReport report, List<AgentExecution> agentExecutions) {
    public IncidentAnalysisResult {
        agentExecutions = agentExecutions == null ? List.of() : List.copyOf(agentExecutions);
    }
}
