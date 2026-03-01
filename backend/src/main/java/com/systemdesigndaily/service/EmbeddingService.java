package com.systemdesigndaily.service;

import com.systemdesigndaily.entity.ArticleChunk;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.ArticleChunkRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class EmbeddingService {

    private static final Logger log = LoggerFactory.getLogger(EmbeddingService.class);

    private final ArticleChunkRepository articleChunkRepository;
    private final LlmClient llmClient;

    public EmbeddingService(ArticleChunkRepository articleChunkRepository,
                            LlmClient llmClient) {
        this.articleChunkRepository = articleChunkRepository;
        this.llmClient = llmClient;
    }

    @Transactional
    public void generateEmbeddings(UUID articleId) {
        List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
        if (chunks.isEmpty()) {
            log.warn("No chunks found for article {}", articleId);
            return;
        }

        log.info("Generating embeddings for {} chunks of article {}", chunks.size(), articleId);

        // Batch processing
        List<String> texts = chunks.stream()
                .map(ArticleChunk::getText)
                .toList();

        List<float[]> embeddings = llmClient.embedBatch(texts);

        for (int i = 0; i < chunks.size(); i++) {
            ArticleChunk chunk = chunks.get(i);
            float[] embedding = embeddings.get(i);
            String embeddingStr = floatArrayToString(embedding);
            articleChunkRepository.updateEmbedding(chunk.getId(), embeddingStr);
        }

        log.info("Generated embeddings for {} chunks of article {}", chunks.size(), articleId);
    }

    public float[] getEmbedding(String text) {
        return llmClient.embed(text);
    }

    /**
     * Convert float array to PostgreSQL vector format: [0.1,0.2,0.3,...]
     */
    public static String floatArrayToString(float[] embedding) {
        return "[" + floatToString(embedding).collect(Collectors.joining(",")) + "]";
    }

    private static java.util.stream.Stream<String> floatToString(float[] arr) {
        String[] result = new String[arr.length];
        for (int i = 0; i < arr.length; i++) {
            result[i] = String.valueOf(arr[i]);
        }
        return Arrays.stream(result);
    }
}
