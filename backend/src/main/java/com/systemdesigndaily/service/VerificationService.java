package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.config.AppConfig;
import com.systemdesigndaily.entity.ArticleChunk;
import com.systemdesigndaily.entity.LearningPack;
import com.systemdesigndaily.entity.ValidationReport;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.ArticleChunkRepository;
import com.systemdesigndaily.repository.ValidationReportRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class VerificationService {

    private static final Logger log = LoggerFactory.getLogger(VerificationService.class);

    private final ValidationReportRepository validationReportRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final LearningPackService learningPackService;
    private final LlmClient llmClient;
    private final PromptService promptService;
    private final ObjectMapper objectMapper;
    private final AppConfig.AppProperties appProperties;

    public VerificationService(ValidationReportRepository validationReportRepository,
                               ArticleChunkRepository articleChunkRepository,
                               LearningPackService learningPackService,
                               LlmClient llmClient,
                               PromptService promptService,
                               ObjectMapper objectMapper,
                               AppConfig.AppProperties appProperties) {
        this.validationReportRepository = validationReportRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.learningPackService = learningPackService;
        this.llmClient = llmClient;
        this.promptService = promptService;
        this.objectMapper = objectMapper;
        this.appProperties = appProperties;
    }

    @Transactional
    public ValidationReport verifyLearningPack(UUID articleId) {
        int maxIterations = appProperties.getMaxVerificationIterations();

        for (int iteration = 0; iteration < maxIterations; iteration++) {
            log.info("Verification iteration {}/{} for article {}", iteration + 1, maxIterations, articleId);

            LearningPack pack = learningPackService.getLatestPack(articleId)
                    .orElseThrow(() -> new IllegalStateException("No learning pack found for article: " + articleId));

            List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
            String chunksContext = chunks.stream()
                    .map(c -> "[Chunk " + c.getChunkIndex() + "]\n" + c.getText())
                    .collect(Collectors.joining("\n\n---\n\n"));

            // Run verification checks
            VerificationResult faithfulness = checkFaithfulness(pack.getPackJson(), chunksContext);
            VerificationResult coverage = checkCoverage(pack.getPackJson(), chunksContext);
            VerificationResult clarity = checkClarity(pack.getPackJson());

            // Collect all issues
            List<String> allIssues = new ArrayList<>();
            allIssues.addAll(faithfulness.issues());
            allIssues.addAll(coverage.issues());
            allIssues.addAll(clarity.issues());

            // If scores are acceptable or this is the last iteration, save report
            boolean acceptable = faithfulness.score() >= 0.8 && coverage.score() >= 0.7 && clarity.score() >= 0.8;

            if (acceptable || iteration == maxIterations - 1) {
                String issuesJson;
                try {
                    issuesJson = objectMapper.writeValueAsString(allIssues);
                } catch (Exception e) {
                    issuesJson = "[]";
                }

                ValidationReport report = ValidationReport.builder()
                        .article(pack.getArticle())
                        .status(acceptable ? "PASSED" : "FAILED")
                        .scoreFaithfulness(faithfulness.score())
                        .scoreCoverage(coverage.score())
                        .scoreClarity(clarity.score())
                        .issuesJson(issuesJson)
                        .generatedAt(LocalDateTime.now())
                        .build();

                return validationReportRepository.save(report);
            }

            // Repair: regenerate learning pack with issues
            log.info("Verification failed (iteration {}), attempting repair. Issues: {}", iteration + 1, allIssues.size());
            repairLearningPack(articleId, pack.getPackJson(), allIssues, chunksContext);
        }

        // Should not reach here, but just in case
        throw new IllegalStateException("Verification loop exceeded for article: " + articleId);
    }

    private VerificationResult checkFaithfulness(String packJson, String chunksContext) {
        String systemPrompt = promptService.render("verifier_faithfulness.txt", Map.of());
        String userPrompt = "Learning Pack:\n" + packJson + "\n\nSource Chunks:\n" + chunksContext;

        String response = llmClient.complete(systemPrompt, userPrompt);
        return parseVerificationResult(response, "faithfulness");
    }

    private VerificationResult checkCoverage(String packJson, String chunksContext) {
        String systemPrompt = promptService.render("verifier_coverage.txt", Map.of());
        String userPrompt = "Learning Pack:\n" + packJson + "\n\nSource Chunks:\n" + chunksContext;

        String response = llmClient.complete(systemPrompt, userPrompt);
        return parseVerificationResult(response, "coverage");
    }

    private VerificationResult checkClarity(String packJson) {
        String systemPrompt = promptService.render("verifier_clarity.txt", Map.of());
        String userPrompt = "Learning Pack:\n" + packJson;

        String response = llmClient.complete(systemPrompt, userPrompt);
        return parseVerificationResult(response, "clarity");
    }

    public VerificationResult parseVerificationResult(String response, String checkType) {
        try {
            String json = extractJson(response);
            JsonNode node = objectMapper.readTree(json);

            double score = node.has("score") ? node.get("score").asDouble() : 0.0;
            List<String> issues = new ArrayList<>();

            if (node.has("issues") && node.get("issues").isArray()) {
                for (JsonNode issue : node.get("issues")) {
                    issues.add(issue.asText());
                }
            }

            return new VerificationResult(score, issues);
        } catch (Exception e) {
            log.error("Failed to parse {} verification result: {}", checkType, e.getMessage());
            return new VerificationResult(0.0, List.of("Failed to parse verification result: " + e.getMessage()));
        }
    }

    private void repairLearningPack(UUID articleId, String currentPackJson, List<String> issues, String chunksContext) {
        String systemPrompt = promptService.render("learning_pack_repair.txt", Map.of());
        String userPrompt = "Current Learning Pack:\n" + currentPackJson +
                "\n\nIssues found:\n" + String.join("\n- ", issues) +
                "\n\nSource Chunks:\n" + chunksContext;

        String response = llmClient.complete(systemPrompt, userPrompt);
        String repairedJson = extractJson(response);

        try {
            objectMapper.readTree(repairedJson);
            // Save as a new version
            learningPackService.generateLearningPack(articleId);
        } catch (Exception e) {
            log.error("Failed to repair learning pack for article {}: {}", articleId, e.getMessage());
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

    public record VerificationResult(double score, List<String> issues) {}
}
