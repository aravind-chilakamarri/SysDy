package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.config.AppConfig;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleChunk;
import com.systemdesigndaily.entity.LearningPack;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.ArticleChunkRepository;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.repository.LearningPackRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class LearningPackService {

    private static final Logger log = LoggerFactory.getLogger(LearningPackService.class);

    private final LearningPackRepository learningPackRepository;
    private final ArticleRepository articleRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final LlmClient llmClient;
    private final PromptService promptService;
    private final ObjectMapper objectMapper;
    private final AppConfig.OpenAiProperties openAiProperties;

    public LearningPackService(LearningPackRepository learningPackRepository,
                               ArticleRepository articleRepository,
                               ArticleChunkRepository articleChunkRepository,
                               LlmClient llmClient,
                               PromptService promptService,
                               ObjectMapper objectMapper,
                               AppConfig.OpenAiProperties openAiProperties) {
        this.learningPackRepository = learningPackRepository;
        this.articleRepository = articleRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.llmClient = llmClient;
        this.promptService = promptService;
        this.objectMapper = objectMapper;
        this.openAiProperties = openAiProperties;
    }

    @Transactional
    public LearningPack generateLearningPack(UUID articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
        if (chunks.isEmpty()) {
            throw new IllegalStateException("No chunks found for article: " + articleId);
        }

        // Build chunks context
        String chunksContext = chunks.stream()
                .map(c -> "[Chunk " + c.getChunkIndex() + "]\n" + c.getText())
                .collect(Collectors.joining("\n\n---\n\n"));

        // Render prompt
        String systemPrompt = promptService.render("learning_pack_generate.txt", Map.of(
                "title", article.getTitle(),
                "source", article.getSource() != null ? article.getSource().getName() : "Unknown"
        ));

        String userPrompt = "Article chunks:\n\n" + chunksContext;

        // Call LLM
        log.info("Generating learning pack for article: {}", article.getTitle());
        String response = llmClient.complete(systemPrompt, userPrompt);

        // Validate JSON
        String packJson = extractJson(response);
        validatePackJson(packJson);

        // Determine version
        int version = learningPackRepository.findTopByArticleIdOrderByVersionDesc(articleId)
                .map(lp -> lp.getVersion() + 1)
                .orElse(1);

        LearningPack pack = LearningPack.builder()
                .article(article)
                .packJson(packJson)
                .model(openAiProperties.getModel())
                .generatedAt(LocalDateTime.now())
                .version(version)
                .build();

        return learningPackRepository.save(pack);
    }

    public Optional<LearningPack> getLatestPack(UUID articleId) {
        return learningPackRepository.findTopByArticleIdOrderByVersionDesc(articleId);
    }

    private String extractJson(String response) {
        // Try to extract JSON from markdown code blocks
        String trimmed = response.trim();
        if (trimmed.startsWith("```json")) {
            trimmed = trimmed.substring(7);
        } else if (trimmed.startsWith("```")) {
            trimmed = trimmed.substring(3);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }

    private void validatePackJson(String json) {
        try {
            JsonNode node = objectMapper.readTree(json);
            if (!node.isObject()) {
                throw new IllegalStateException("Learning pack JSON must be an object");
            }
        } catch (Exception e) {
            throw new IllegalStateException("Invalid learning pack JSON: " + e.getMessage(), e);
        }
    }
}
