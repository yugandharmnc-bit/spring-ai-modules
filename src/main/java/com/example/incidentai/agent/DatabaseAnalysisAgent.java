package com.example.incidentai.agent;

import com.example.incidentai.model.agent.DatabaseFindings;
import com.example.incidentai.model.agent.SpecialistInput;
import org.springframework.stereotype.Component;

@Component
public class DatabaseAnalysisAgent {
    private final StructuredAgentClient client;
    private final PromptCatalog prompts;
    private final AgentInputSerializer serializer;

    public DatabaseAnalysisAgent(StructuredAgentClient client, PromptCatalog prompts, AgentInputSerializer serializer) {
        this.client = client;
        this.prompts = prompts;
        this.serializer = serializer;
    }

    public DatabaseFindings analyze(SpecialistInput input) {
        return client.generate(prompts.get("database-analysis"), serializer.toJson(input), DatabaseFindings.class);
    }
}
