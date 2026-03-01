package com.systemdesigndaily.controller;

import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.pipeline.ArticlePipeline;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.service.IngestionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

@RestController
@RequestMapping("/ops")
@Tag(name = "Operations", description = "Admin operations for content pipeline")
public class OpsController {

    private static final Logger log = LoggerFactory.getLogger(OpsController.class);

    private final IngestionService ingestionService;
    private final ArticlePipeline articlePipeline;
    private final ArticleRepository articleRepository;

    public OpsController(IngestionService ingestionService,
                        ArticlePipeline articlePipeline,
                        ArticleRepository articleRepository) {
        this.ingestionService = ingestionService;
        this.articlePipeline = articlePipeline;
        this.articleRepository = articleRepository;
    }

    @PostMapping("/refresh")
    @Operation(summary = "Trigger RSS feed ingestion for all sources")
    public ResponseEntity<Map<String, Object>> refresh() {
        int count = ingestionService.refreshAllSources();
        return ResponseEntity.ok(Map.of(
                "status", "completed",
                "newArticles", count
        ));
    }

    @PostMapping("/rebuild/{articleId}")
    @Operation(summary = "Re-extract and regenerate all content for an article (async)")
    public ResponseEntity<Map<String, String>> rebuild(@PathVariable UUID articleId) {
        // Verify article exists
        articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        // Run pipeline asynchronously so frontend doesn't timeout
        CompletableFuture.runAsync(() -> {
            try {
                articlePipeline.processArticle(articleId);
            } catch (Exception e) {
                log.error("Async pipeline failed for article {}: {}", articleId, e.getMessage(), e);
            }
        });

        return ResponseEntity.accepted().body(Map.of(
                "status", "processing",
                "articleId", articleId.toString()
        ));
    }

    @GetMapping("/status/{articleId}")
    @Operation(summary = "Get pipeline processing status for an article")
    public ResponseEntity<Map<String, Object>> getStatus(@PathVariable UUID articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        String status = article.getStatus().name();
        int step = getStepNumber(article.getStatus());
        int totalSteps = 7;
        String stepLabel = getStepLabel(article.getStatus());
        boolean done = article.getStatus() == ArticleStatus.PROCESSED;
        boolean failed = article.getStatus() == ArticleStatus.FAILED;

        return ResponseEntity.ok(Map.of(
                "status", status,
                "step", step,
                "totalSteps", totalSteps,
                "stepLabel", stepLabel,
                "done", done,
                "failed", failed
        ));
    }

    @PostMapping("/process-pending")
    @Operation(summary = "Process all NEW articles (extract, chunk, learning pack, terms, quiz). Limit 10 to avoid overload.")
    public ResponseEntity<Map<String, Object>> processPending(
            @RequestParam(defaultValue = "10") int limit) {
        List<UUID> newIds = articleRepository.findByStatus(ArticleStatus.NEW).stream()
                .limit(Math.min(limit, 10))
                .map(Article::getId)
                .toList();

        // Run async
        CompletableFuture.runAsync(() -> {
            for (UUID id : newIds) {
                try {
                    articlePipeline.processArticle(id);
                } catch (Exception e) {
                    log.error("Pipeline failed for article {}: {}", id, e.getMessage());
                }
            }
        });

        return ResponseEntity.accepted().body(Map.of(
                "status", "processing",
                "total", newIds.size()
        ));
    }

    private int getStepNumber(ArticleStatus status) {
        return switch (status) {
            case NEW, FETCHED -> 0;
            case EXTRACTING -> 1;
            case EXTRACTED, CHUNKING -> 2;
            case CHUNKED, EMBEDDING -> 3;
            case GENERATING_PACK -> 4;
            case VERIFYING -> 5;
            case DETECTING_TERMS -> 6;
            case GENERATING_QUIZ -> 7;
            case PROCESSED -> 7;
            case FAILED -> -1;
        };
    }

    private String getStepLabel(ArticleStatus status) {
        return switch (status) {
            case NEW, FETCHED -> "Waiting...";
            case EXTRACTING -> "Extracting article content...";
            case EXTRACTED, CHUNKING -> "Chunking into sections...";
            case CHUNKED, EMBEDDING -> "Generating embeddings...";
            case GENERATING_PACK -> "Generating learning pack (LLM)...";
            case VERIFYING -> "Verifying accuracy...";
            case DETECTING_TERMS -> "Detecting key terms...";
            case GENERATING_QUIZ -> "Generating quiz...";
            case PROCESSED -> "Complete!";
            case FAILED -> "Failed";
        };
    }
}
