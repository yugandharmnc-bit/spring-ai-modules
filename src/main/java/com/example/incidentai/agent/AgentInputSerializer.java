package com.example.incidentai.agent;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

@Component
public class AgentInputSerializer {
    private final ObjectMapper objectMapper;
    public AgentInputSerializer(ObjectMapper objectMapper) { this.objectMapper = objectMapper; }
    public String toJson(Object input) {
        try {
            return objectMapper.writeValueAsString(input);
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize agent input.", exception);
        }
    }
}
