package com.example.incidentai.model.agent;

import com.example.incidentai.model.request.IncidentRequest;
import com.example.incidentai.model.response.AgentExecution;
import java.util.List;

public record SupervisorReportInput(IncidentRequest incident, SupervisorPlan plan, LogFindings logFindings,
                                    DatabaseFindings databaseFindings, KnowledgeFindings knowledgeFindings,
                                    ValidationResult validationResult, List<AgentExecution> executions) {
}
