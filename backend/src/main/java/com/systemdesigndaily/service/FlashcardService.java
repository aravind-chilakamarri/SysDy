package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.dto.FlashcardDTO;
import com.systemdesigndaily.entity.*;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class FlashcardService {

    private static final Logger log = LoggerFactory.getLogger(FlashcardService.class);

    private final FlashcardRepository flashcardRepository;
    private final ArticleRepository articleRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final UserRepository userRepository;
    private final LlmClient llmClient;
    private final PromptService promptService;
    private final ObjectMapper objectMapper;

    public FlashcardService(FlashcardRepository flashcardRepository,
                            ArticleRepository articleRepository,
                            ArticleChunkRepository articleChunkRepository,
                            UserRepository userRepository,
                            LlmClient llmClient,
                            PromptService promptService,
                            ObjectMapper objectMapper) {
        this.flashcardRepository = flashcardRepository;
        this.articleRepository = articleRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.userRepository = userRepository;
        this.llmClient = llmClient;
        this.promptService = promptService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public List<Flashcard> generateFlashcards(UUID userId, UUID articleId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
        String chunksContext = chunks.stream()
                .map(c -> "[Chunk " + c.getChunkIndex() + "]\n" + c.getText())
                .collect(Collectors.joining("\n\n---\n\n"));

        String systemPrompt = promptService.render("flashcards_generate.txt", Map.of(
                "title", article.getTitle()
        ));

        String response = llmClient.complete(systemPrompt, chunksContext);
        String cardsJson = extractJson(response);

        List<Flashcard> flashcards = new ArrayList<>();
        try {
            JsonNode cardsNode = objectMapper.readTree(cardsJson);
            JsonNode cardsArray = cardsNode.has("cards") ? cardsNode.get("cards") : cardsNode;

            if (cardsArray.isArray()) {
                for (JsonNode cardNode : cardsArray) {
                    Flashcard flashcard = Flashcard.builder()
                            .user(user)
                            .article(article)
                            .cardJson(objectMapper.writeValueAsString(cardNode))
                            .ease(2.5)
                            .intervalDays(1)
                            .dueAt(LocalDateTime.now())
                            .build();
                    flashcards.add(flashcardRepository.save(flashcard));
                }
            }
        } catch (Exception e) {
            log.error("Failed to parse flashcards JSON for article {}: {}", articleId, e.getMessage());
            throw new RuntimeException("Failed to generate flashcards", e);
        }

        log.info("Generated {} flashcards for user {} on article {}", flashcards.size(), userId, articleId);
        return flashcards;
    }

    public List<FlashcardDTO> getDueFlashcards(UUID userId) {
        return flashcardRepository.findByUserIdAndDueAtBefore(userId, LocalDateTime.now()).stream()
                .map(this::toDTO)
                .toList();
    }

    /**
     * SM-2 algorithm for spaced repetition.
     * Quality: 0 = complete blackout, 5 = perfect recall
     */
    @Transactional
    public FlashcardDTO reviewFlashcard(UUID flashcardId, int quality) {
        Flashcard flashcard = flashcardRepository.findById(flashcardId)
                .orElseThrow(() -> new IllegalArgumentException("Flashcard not found: " + flashcardId));

        double ease = flashcard.getEase();
        int interval = flashcard.getIntervalDays();

        if (quality < 3) {
            // Failed review: reset
            interval = 1;
        } else {
            // Successful review
            if (interval == 1) {
                interval = 6;
            } else {
                interval = (int) Math.round(interval * ease);
            }
        }

        // Update ease factor: EF' = EF + (0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
        ease = ease + (0.1 - (5 - quality) * (0.08 + (5 - quality) * 0.02));
        ease = Math.max(1.3, ease); // Minimum ease of 1.3

        flashcard.setEase(ease);
        flashcard.setIntervalDays(interval);
        flashcard.setDueAt(LocalDateTime.now().plusDays(interval));

        flashcard = flashcardRepository.save(flashcard);

        log.debug("Reviewed flashcard {}: quality={}, new ease={}, new interval={}",
                flashcardId, quality, ease, interval);

        return toDTO(flashcard);
    }

    private FlashcardDTO toDTO(Flashcard flashcard) {
        try {
            JsonNode card = objectMapper.readTree(flashcard.getCardJson());
            return new FlashcardDTO(
                    flashcard.getId(),
                    card,
                    flashcard.getEase(),
                    flashcard.getIntervalDays(),
                    flashcard.getDueAt()
            );
        } catch (Exception e) {
            return new FlashcardDTO(
                    flashcard.getId(),
                    null,
                    flashcard.getEase(),
                    flashcard.getIntervalDays(),
                    flashcard.getDueAt()
            );
        }
    }

    private String extractJson(String response) {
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
}
