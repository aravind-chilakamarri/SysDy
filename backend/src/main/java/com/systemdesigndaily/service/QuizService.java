package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.systemdesigndaily.config.AppConfig;
import com.systemdesigndaily.dto.QuizDTO;
import com.systemdesigndaily.dto.QuizResultDTO;
import com.systemdesigndaily.entity.*;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
public class QuizService {

    private static final Logger log = LoggerFactory.getLogger(QuizService.class);

    private final QuizRepository quizRepository;
    private final QuizAttemptRepository quizAttemptRepository;
    private final ArticleRepository articleRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final UserRepository userRepository;
    private final LlmClient llmClient;
    private final PromptService promptService;
    private final ObjectMapper objectMapper;
    private final AppConfig.OpenAiProperties openAiProperties;

    public QuizService(QuizRepository quizRepository,
                       QuizAttemptRepository quizAttemptRepository,
                       ArticleRepository articleRepository,
                       ArticleChunkRepository articleChunkRepository,
                       UserRepository userRepository,
                       LlmClient llmClient,
                       PromptService promptService,
                       ObjectMapper objectMapper,
                       AppConfig.OpenAiProperties openAiProperties) {
        this.quizRepository = quizRepository;
        this.quizAttemptRepository = quizAttemptRepository;
        this.articleRepository = articleRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.userRepository = userRepository;
        this.llmClient = llmClient;
        this.promptService = promptService;
        this.objectMapper = objectMapper;
        this.openAiProperties = openAiProperties;
    }

    @Transactional
    public Quiz generateQuiz(UUID articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
        String chunksContext = chunks.stream()
                .map(c -> "[Chunk " + c.getChunkIndex() + "]\n" + c.getText())
                .collect(Collectors.joining("\n\n---\n\n"));

        String systemPrompt = promptService.render("quiz_generate.txt", Map.of(
                "title", article.getTitle(),
                "source", article.getSource() != null ? article.getSource().getName() : "Unknown"
        ));

        String response = llmClient.complete(systemPrompt, chunksContext);
        String quizJson = extractJson(response);

        Quiz quiz = Quiz.builder()
                .article(article)
                .quizJson(quizJson)
                .generatedAt(LocalDateTime.now())
                .model(openAiProperties.getModel())
                .build();

        log.info("Generated quiz for article: {}", article.getTitle());
        return quizRepository.save(quiz);
    }

    public QuizDTO getQuiz(UUID articleId) {
        List<Quiz> quizzes = quizRepository.findByArticleId(articleId);
        if (quizzes.isEmpty()) {
            throw new IllegalArgumentException("No quiz found for article: " + articleId);
        }

        Quiz quiz = quizzes.getLast();
        try {
            JsonNode root = objectMapper.readTree(quiz.getQuizJson());
            // LLM returns { "questions": [ ... ] }; unwrap to array for API
            JsonNode questions = root.has("questions") && root.get("questions").isArray()
                    ? root.get("questions")
                    : root.isArray() ? root : objectMapper.createArrayNode();
            return new QuizDTO(quiz.getId(), articleId, questions);
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse quiz JSON", e);
        }
    }

    @Transactional
    public QuizResultDTO submitQuiz(UUID userId, UUID articleId, JsonNode answers) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));

        List<Quiz> quizzes = quizRepository.findByArticleId(articleId);
        if (quizzes.isEmpty()) {
            throw new IllegalArgumentException("No quiz found for article: " + articleId);
        }

        Quiz quiz = quizzes.getLast();
        JsonNode questions;
        try {
            questions = objectMapper.readTree(quiz.getQuizJson());
        } catch (Exception e) {
            throw new RuntimeException("Failed to parse quiz JSON", e);
        }

        // Score the quiz
        int total = 0;
        int correct = 0;
        ArrayNode details = objectMapper.createArrayNode();

        if (questions.has("questions") && questions.get("questions").isArray()) {
            for (JsonNode question : questions.get("questions")) {
                total++;
                String questionId = question.has("id") ? question.get("id").asText() : String.valueOf(total);
                String correctAnswer = question.has("correct_answer") ? question.get("correct_answer").asText() : "";
                String userAnswer = answers.has(questionId) ? answers.get(questionId).asText() : "";

                boolean isCorrect = correctAnswer.equalsIgnoreCase(userAnswer.trim());
                if (isCorrect) correct++;

                ObjectNode detail = objectMapper.createObjectNode();
                detail.put("question_id", questionId);
                detail.put("correct", isCorrect);
                detail.put("expected", correctAnswer);
                detail.put("given", userAnswer);
                details.add(detail);
            }
        }

        double score = total > 0 ? (double) correct / total : 0.0;

        // Save attempt
        try {
            QuizAttempt attempt = QuizAttempt.builder()
                    .user(user)
                    .quiz(quiz)
                    .score(score)
                    .answersJson(objectMapper.writeValueAsString(answers))
                    .attemptedAt(LocalDateTime.now())
                    .build();
            quizAttemptRepository.save(attempt);
        } catch (Exception e) {
            log.error("Failed to save quiz attempt", e);
        }

        return new QuizResultDTO(score, total, details);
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
