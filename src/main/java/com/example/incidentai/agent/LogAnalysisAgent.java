package com.example.incidentai.agent;

import com.example.incidentai.model.agent.LogFindings;
import com.example.incidentai.model.agent.SpecialistInput;
import org.springframework.stereotype.Component;

@Component
public class LogAnalysisAgent {
    private final StructuredAgentClient client;
    private final PromptCatalog prompts;
    private final AgentInputSerializer serializer;

    public LogAnalysisAgent(StructuredAgentClient client, PromptCatalog prompts, AgentInputSerializer serializer) {
        this.client = client;
        this.prompts = prompts;
        this.serializer = serializer;
    }

    public LogFindings analyze(SpecialistInput input) {
        return client.generate(prompts.get("log-analysis"), serializer.toJson(input), LogFindings.class);
    }
}
