package com.example.incidentai.agent;

import com.example.incidentai.model.agent.ValidationInput;
import com.example.incidentai.model.agent.ValidationResult;
import org.springframework.stereotype.Component;

@Component
public class ValidationAgent {
    private final StructuredAgentClient client;
    private final PromptCatalog prompts;
    private final AgentInputSerializer serializer;
    private final IncidentValidationPolicy validationPolicy;

    public ValidationAgent(StructuredAgentClient client, PromptCatalog prompts, AgentInputSerializer serializer,
                          IncidentValidationPolicy validationPolicy) {
        this.client = client;
        this.prompts = prompts;
        this.serializer = serializer;
        this.validationPolicy = validationPolicy;
    }

    public ValidationResult validate(ValidationInput input) {
        ValidationResult result = client.generate(prompts.get("validation"), serializer.toJson(input), ValidationResult.class);
        if (result == null) throw new IllegalStateException("Validation agent returned no structured result.");
        return validationPolicy.enforce(input, result);
    }
}
