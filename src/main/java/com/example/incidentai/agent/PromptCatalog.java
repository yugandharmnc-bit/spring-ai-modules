package com.example.incidentai.agent;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class PromptCatalog {
    private final ConcurrentMap<String, String> prompts = new ConcurrentHashMap<>();

    public String get(String name) {
        return prompts.computeIfAbsent(name, key -> {
            if (!key.matches("[a-z-]+")) throw new IllegalArgumentException("Invalid prompt name.");
            try (var input = new ClassPathResource("prompts/" + key + ".txt").getInputStream()) {
                return new String(input.readAllBytes(), StandardCharsets.UTF_8);
            } catch (IOException exception) {
                throw new IllegalStateException("Unable to load agent prompt: " + key, exception);
            }
        });
    }
}
