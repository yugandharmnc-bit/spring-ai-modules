package com.example.incidentai.controller;

import com.example.incidentai.model.response.DocumentUploadResponse;
import com.example.incidentai.service.KnowledgeIngestionService;
import jakarta.validation.constraints.NotNull;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@Validated
@RestController
@RequestMapping("/api/knowledge")
public class KnowledgeController {
    private final KnowledgeIngestionService ingestionService;

    public KnowledgeController(KnowledgeIngestionService ingestionService) { this.ingestionService = ingestionService; }

    @PostMapping("/documents")
    @ResponseStatus(HttpStatus.CREATED)
    public DocumentUploadResponse upload(@RequestParam("file") @NotNull MultipartFile file,
                                         @RequestAttribute("correlationId") String correlationId) {
        KnowledgeIngestionService.IngestionResult result = ingestionService.ingest(file, correlationId);
        return new DocumentUploadResponse(result.sourceDocument(), result.extractedCharacters(),
                result.chunksStored(), "Document indexed for incident knowledge retrieval.");
    }
}
