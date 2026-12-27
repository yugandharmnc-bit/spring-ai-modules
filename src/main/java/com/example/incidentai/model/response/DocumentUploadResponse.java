package com.example.incidentai.model.response;

public record DocumentUploadResponse(String sourceDocument, int extractedCharacters, int chunksStored, String message) {
}
