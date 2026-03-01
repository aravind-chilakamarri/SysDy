package com.systemdesigndaily.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.dto.ArticleDetailResponse;
import com.systemdesigndaily.dto.ArticleDTO;
import com.systemdesigndaily.dto.ArticleSummaryDTO;
import com.systemdesigndaily.dto.ValidationReportDTO;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.repository.ValidationReportRepository;
import com.systemdesigndaily.service.ArticleService;
import com.systemdesigndaily.service.AuthService;
import com.systemdesigndaily.service.LearningPackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/articles")
@Tag(name = "Articles", description = "Article management")
public class ArticleController {

    private final ArticleService articleService;
    private final AuthService authService;
    private final LearningPackService learningPackService;
    private final ValidationReportRepository validationReportRepository;
    private final ObjectMapper objectMapper;

    public ArticleController(ArticleService articleService, AuthService authService,
                            LearningPackService learningPackService,
                            ValidationReportRepository validationReportRepository,
                            ObjectMapper objectMapper) {
        this.articleService = articleService;
        this.authService = authService;
        this.learningPackService = learningPackService;
        this.validationReportRepository = validationReportRepository;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    @Operation(summary = "List articles with optional filters")
    public ResponseEntity<List<ArticleSummaryDTO>> getArticles(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String query,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {

        if (principal == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        User user = authService.getCurrentUser(principal);
        List<ArticleSummaryDTO> articles = articleService.getArticles(user.getId(), status, query, page, size);
        return ResponseEntity.ok(articles);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get article details with learning pack")
    public ResponseEntity<ArticleDetailResponse> getArticle(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable UUID id) {

        User user = authService.getCurrentUser(principal);
        ArticleDTO article = articleService.getArticleWithDetails(id, user.getId());

        JsonNode learningPack = null;
        var pack = learningPackService.getLatestPack(id);
        if (pack.isPresent()) {
            try {
                learningPack = objectMapper.readTree(pack.get().getPackJson());
            } catch (Exception ignored) {
                // Ignore parse errors
            }
        }

        ValidationReportDTO validationReport = null;
        var report = validationReportRepository.findTopByArticleIdOrderByGeneratedAtDesc(id);
        if (report.isPresent()) {
            var vr = report.get();
            JsonNode issues = null;
            try {
                if (vr.getIssuesJson() != null) {
                    issues = objectMapper.readTree(vr.getIssuesJson());
                }
            } catch (Exception ignored) {
                // Ignore
            }
            validationReport = new ValidationReportDTO(
                    vr.getStatus(),
                    vr.getScoreFaithfulness(),
                    vr.getScoreCoverage(),
                    vr.getScoreClarity(),
                    issues
            );
        }

        return ResponseEntity.ok(new ArticleDetailResponse(article, learningPack, validationReport));
    }

    @PostMapping("/{id}/read")
    @Operation(summary = "Mark article as read")
    public ResponseEntity<Void> markAsRead(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable UUID id) {

        User user = authService.getCurrentUser(principal);
        articleService.markAsRead(user.getId(), id);
        return ResponseEntity.ok().build();
    }
}
