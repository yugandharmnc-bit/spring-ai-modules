package com.example.incidentai.model.agent;

public record RetrievedDocument(String sourceDocument, String reference, String excerpt, double similarity) {
    public RetrievedDocument {
        sourceDocument = sourceDocument == null ? "unknown source" : sourceDocument;
        reference = reference == null ? "" : reference;
        excerpt = excerpt == null ? "" : excerpt;
        similarity = Double.isFinite(similarity) ? Math.max(0, Math.min(1, similarity)) : 0;
    }
}
