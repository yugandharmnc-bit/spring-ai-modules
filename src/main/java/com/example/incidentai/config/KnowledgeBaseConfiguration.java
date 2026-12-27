package com.example.incidentai.config;

import org.springframework.ai.transformer.splitter.TokenTextSplitter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class KnowledgeBaseConfiguration {
    @Bean
    TokenTextSplitter knowledgeTextSplitter() {
        return TokenTextSplitter.builder()
                .withChunkSize(700)
                .withChunkOverlap(80)
                .withMinChunkSizeChars(250)
                .withMinChunkLengthToEmbed(20)
                .withMaxNumChunks(500)
                .withKeepSeparator(true)
                .build();
    }
}
