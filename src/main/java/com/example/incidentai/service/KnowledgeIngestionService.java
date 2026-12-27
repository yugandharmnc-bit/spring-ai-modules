package com.example.incidentai.service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.apache.pdfbox.Loader;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.document.Document;
import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.ai.vectorstore.VectorStore;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class KnowledgeIngestionService {
    private static final Logger log = LoggerFactory.getLogger(KnowledgeIngestionService.class);
    private static final long MAX_BYTES = 10L * 1024 * 1024;
    private static final int MAX_PDF_PAGES = 100;
    private static final int MAX_EXTRACTED_CHARS = 200_000;

    private final VectorStore vectorStore;
    private final TokenTextSplitter splitter;

    public KnowledgeIngestionService(VectorStore vectorStore, TokenTextSplitter splitter) {
        this.vectorStore = vectorStore;
        this.splitter = splitter;
    }

    public IngestionResult ingest(MultipartFile file, String correlationId) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Upload a non-empty PDF or text file.");
        if (file.getSize() > MAX_BYTES) throw new IllegalArgumentException("File exceeds the 10 MB upload limit.");
        String sourceName = safeFilename(file.getOriginalFilename());
        String lowerName = sourceName.toLowerCase(Locale.ROOT);
        String contentType = file.getContentType() == null ? "" : file.getContentType().toLowerCase(Locale.ROOT);

        try {
            byte[] bytes = file.getBytes();
            List<Document> pages;
            if (lowerName.endsWith(".pdf") || contentType.equals("application/pdf")) {
                pages = extractPdf(bytes, sourceName);
            } else if (lowerName.endsWith(".txt") || contentType.startsWith("text/plain")) {
                pages = extractText(bytes, sourceName);
            } else {
                throw new IllegalArgumentException("Only PDF and plain text (.txt) files are supported.");
            }

            int extractedChars = pages.stream().mapToInt(page -> page.getText().length()).sum();
            if (extractedChars == 0) throw new IllegalArgumentException("The uploaded file did not contain extractable text.");
            if (extractedChars > MAX_EXTRACTED_CHARS) throw new IllegalArgumentException("Extracted content exceeds the 200,000 character limit.");

            List<Document> split = splitter.apply(pages);
            if (split.isEmpty()) throw new IllegalArgumentException("No indexable text chunks were extracted from the file.");
            String ingestionId = UUID.randomUUID().toString();
            List<Document> indexed = new ArrayList<>(split.size());
            for (int i = 0; i < split.size(); i++) {
                Document chunk = split.get(i);
                Map<String, Object> metadata = new LinkedHashMap<>(chunk.getMetadata());
                metadata.put("sourceDocument", sourceName);
                metadata.put("chunkIndex", i + 1);
                metadata.put("ingestionId", ingestionId);
                metadata.put("correlationId", correlationId);
                indexed.add(new Document(chunk.getText(), metadata));
            }
            vectorStore.add(indexed);
            log.info("Knowledge document indexed correlationId={} source={} chars={} chunks={}",
                    correlationId, sourceName, extractedChars, indexed.size());
            return new IngestionResult(sourceName, extractedChars, indexed.size());
        } catch (IOException exception) {
            throw new IllegalArgumentException("Could not read or parse the uploaded document.", exception);
        }
    }

    private List<Document> extractText(byte[] bytes, String sourceName) {
        String text = new String(bytes, StandardCharsets.UTF_8)
                .replace("\u0000", "")
                .replaceAll("[\\p{Cc}&&[^\\r\\n\\t]]", "");
        if (text.length() > MAX_EXTRACTED_CHARS) throw new IllegalArgumentException("Text file exceeds the 200,000 character limit.");
        return List.of(new Document(text, Map.of("sourceDocument", sourceName, "page", 1)));
    }

    private List<Document> extractPdf(byte[] bytes, String sourceName) throws IOException {
        try (PDDocument pdf = Loader.loadPDF(bytes)) {
            if (pdf.getNumberOfPages() > MAX_PDF_PAGES) {
                throw new IllegalArgumentException("PDF exceeds the 100 page limit.");
            }
            PDFTextStripper stripper = new PDFTextStripper();
            List<Document> pages = new ArrayList<>();
            int totalChars = 0;
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                String text = stripper.getText(pdf).strip();
                totalChars += text.length();
                if (totalChars > MAX_EXTRACTED_CHARS) {
                    throw new IllegalArgumentException("Extracted content exceeds the 200,000 character limit.");
                }
                if (!text.isBlank()) pages.add(new Document(text, Map.of("sourceDocument", sourceName, "page", page)));
            }
            return pages;
        }
    }

    private String safeFilename(String filename) {
        if (filename == null || filename.isBlank()) throw new IllegalArgumentException("The upload must include a file name.");
        String base = Path.of(filename.replace('\\', '/')).getFileName().toString();
        String safe = base.replaceAll("[^A-Za-z0-9._-]", "_");
        if (safe.isBlank() || safe.length() > 180) throw new IllegalArgumentException("File name is invalid or too long.");
        return safe;
    }

    public record IngestionResult(String sourceDocument, int extractedCharacters, int chunksStored) { }
}
