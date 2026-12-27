package com.example.incidentai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import org.junit.jupiter.api.Test;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.mock.web.MockMultipartFile;

class KnowledgeIngestionServiceTest {

    @Test
    void extractsChunksAndStoresSafeSourceMetadata() {
        VectorStore vectorStore = org.mockito.Mockito.mock(VectorStore.class);
        TokenTextSplitter splitter = TokenTextSplitter.builder().withChunkSize(100).withMinChunkSizeChars(20).build();
        KnowledgeIngestionService service = new KnowledgeIngestionService(vectorStore, splitter);
        String text = "Connection pool troubleshooting. Set a suitable pool size. " .repeat(30);
        MockMultipartFile file = new MockMultipartFile("file", "../pool-notes.txt", "text/plain", text.getBytes());

        var result = service.ingest(file, "corr-1");

        assertEquals("pool-notes.txt", result.sourceDocument());
        assertTrue(result.chunksStored() > 0);
        verify(vectorStore).add(org.mockito.ArgumentMatchers.argThat(chunks -> chunks.stream()
                .allMatch(chunk -> "pool-notes.txt".equals(chunk.getMetadata().get("sourceDocument")))));
    }

    @Test
    void rejectsUnsupportedFileTypeBeforeVectorStoreCall() {
        VectorStore vectorStore = org.mockito.Mockito.mock(VectorStore.class);
        KnowledgeIngestionService service = new KnowledgeIngestionService(vectorStore, TokenTextSplitter.builder().build());
        MockMultipartFile file = new MockMultipartFile("file", "incident.exe", "application/octet-stream", new byte[]{1, 2, 3});

        assertThrows(IllegalArgumentException.class, () -> service.ingest(file, "corr-1"));
        verifyNoInteractions(vectorStore);
    }
}
