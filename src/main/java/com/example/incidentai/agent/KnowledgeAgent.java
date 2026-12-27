package com.example.incidentai.agent;

import com.example.incidentai.config.KnowledgeProperties;
import com.example.incidentai.model.agent.KnowledgeFindings;
import com.example.incidentai.model.agent.RetrievedDocument;
import com.example.incidentai.model.agent.SpecialistInput;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.ai.document.Document;
import org.springframework.ai.vectorstore.SearchRequest;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Component;

@Component
public class KnowledgeAgent {
    private final VectorStore vectorStore;
    private final StructuredAgentClient client;
    private final PromptCatalog prompts;
    private final AgentInputSerializer serializer;
    private final KnowledgeProperties properties;

    public KnowledgeAgent(VectorStore vectorStore, StructuredAgentClient client, PromptCatalog prompts,
                          AgentInputSerializer serializer, KnowledgeProperties properties) {
        this.vectorStore = vectorStore;
        this.client = client;
        this.prompts = prompts;
        this.serializer = serializer;
        this.properties = properties;
    }

    public KnowledgeFindings analyze(SpecialistInput input) {
        List<Document> documents = vectorStore.similaritySearch(SearchRequest.builder()
                .query(buildQuery(input))
                .topK(properties.getTopK())
                .similarityThreshold(properties.getSimilarityThreshold())
                .build());
        List<RetrievedDocument> references = toReferences(documents == null ? List.of() : documents);
        if (references.isEmpty()) {
            return new KnowledgeFindings(List.of(), List.of(),
                    List.of("No matching knowledge-base chunks were retrieved; there is no document-backed recommendation."),
                    List.of());
        }
        KnowledgeInput knowledgeInput = new KnowledgeInput(input, references);
        KnowledgeFindings generated = client.generate(prompts.get("knowledge-analysis"),
                serializer.toJson(knowledgeInput), KnowledgeFindings.class);
        if (generated == null) {
            throw new IllegalStateException("Knowledge agent returned no structured findings.");
        }
        return new KnowledgeFindings(generated.recommendations(), references,
                generated.supportingEvidence(), generated.generalModelContext());
    }

    private String buildQuery(SpecialistInput input) {
        var incident = input.incident();
        return (incident.applicationName() + " " + incident.description() + " "
                + safe(incident.applicationLogs()) + " " + safe(incident.databaseLogs())).substring(0,
                Math.min(8000, incident.applicationName().length() + incident.description().length()
                        + safe(incident.applicationLogs()).length() + safe(incident.databaseLogs()).length() + 3));
    }

    private List<RetrievedDocument> toReferences(List<Document> documents) {
        List<RetrievedDocument> refs = new ArrayList<>();
        int remaining = properties.getMaxContextChars();
        for (Document document : documents) {
            if (document == null || document.getText() == null || document.getText().isBlank() || remaining <= 0) continue;
            Map<String, Object> metadata = document.getMetadata();
            String source = String.valueOf(metadata.getOrDefault("sourceDocument", "unknown source"));
            String page = String.valueOf(metadata.getOrDefault("page", ""));
            String chunk = String.valueOf(metadata.getOrDefault("chunkIndex", ""));
            String reference = "page=" + page + ", chunk=" + chunk;
            String text = document.getText();
            if (text.length() > remaining) text = text.substring(0, remaining);
            Double score = document.getScore();
            refs.add(new RetrievedDocument(source, reference, text, score == null ? 0 : score));
            remaining -= text.length();
        }
        return List.copyOf(refs);
    }

    private String safe(String value) { return value == null ? "" : value; }

    private record KnowledgeInput(SpecialistInput incident, List<RetrievedDocument> retrievedDocuments) { }
}
