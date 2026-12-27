package com.example.incidentai.agent;

import com.example.incidentai.model.agent.IncidentReport;
import com.example.incidentai.model.agent.SupervisorPlan;
import com.example.incidentai.model.agent.SupervisorReportInput;
import com.example.incidentai.model.request.IncidentRequest;
import org.springframework.stereotype.Component;

@Component
public class SupervisorAgent {
    private final StructuredAgentClient client;
    private final PromptCatalog prompts;
    private final AgentInputSerializer serializer;

    public SupervisorAgent(StructuredAgentClient client, PromptCatalog prompts, AgentInputSerializer serializer) {
        this.client = client;
        this.prompts = prompts;
        this.serializer = serializer;
    }

    public SupervisorPlan triage(IncidentRequest incident) {
        return client.generate(prompts.get("supervisor-triage"), serializer.toJson(incident), SupervisorPlan.class);
    }

    public IncidentReport createReport(SupervisorReportInput input) {
        return client.generate(prompts.get("supervisor-report"), serializer.toJson(input), IncidentReport.class);
    }
}
