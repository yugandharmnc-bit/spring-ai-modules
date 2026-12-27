package com.example.incidentai.agent;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.stereotype.Component;

@Component
public class SpringAiStructuredAgentClient implements StructuredAgentClient {
    private final ChatClient chatClient;

    public SpringAiStructuredAgentClient(ChatClient.Builder builder) {
        this.chatClient = builder.build();
    }

    @Override
    public <T> T generate(String systemPrompt, String userInputJson, Class<T> responseType) {
        return chatClient.prompt()
                .system(systemPrompt)
                .user(userInputJson)
                .call()
                .entity(responseType);
    }
}
