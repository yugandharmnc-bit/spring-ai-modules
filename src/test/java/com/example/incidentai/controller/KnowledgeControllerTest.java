package com.example.incidentai.controller;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import com.example.incidentai.service.KnowledgeIngestionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class KnowledgeControllerTest {
    private KnowledgeIngestionService service;
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        service = org.mockito.Mockito.mock(KnowledgeIngestionService.class);
        mvc = MockMvcBuilders.standaloneSetup(new KnowledgeController(service)).build();
        when(service.ingest(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("corr-doc")))
                .thenReturn(new KnowledgeIngestionService.IngestionResult("runbook.txt", 88, 2));
    }

    @Test
    void uploadReturnsCreatedChunkSummary() throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "runbook.txt", "text/plain", "Pool guidance".getBytes());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart("/api/knowledge/documents")
                        .file(file).requestAttr("correlationId", "corr-doc"))
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.status().isCreated())
                .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath("$.chunksStored").value(2));
        verify(service).ingest(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.eq("corr-doc"));
    }
}
