package com.example.incidentai.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "incident.knowledge")
public class KnowledgeProperties {
    private int topK = 4;
    private double similarityThreshold = 0.55;
    private int maxContextChars = 10000;
    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = Math.max(1, Math.min(10, topK)); }
    public double getSimilarityThreshold() { return similarityThreshold; }
    public void setSimilarityThreshold(double similarityThreshold) { this.similarityThreshold = Math.max(0, Math.min(1, similarityThreshold)); }
    public int getMaxContextChars() { return maxContextChars; }
    public void setMaxContextChars(int maxContextChars) { this.maxContextChars = Math.max(1000, Math.min(30000, maxContextChars)); }
}
