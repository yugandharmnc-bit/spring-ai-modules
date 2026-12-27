package com.example.incidentai.agent;

public interface StructuredAgentClient {
    <T> T generate(String systemPrompt, String userInputJson, Class<T> responseType);
}
