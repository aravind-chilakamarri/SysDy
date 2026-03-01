package com.systemdesigndaily.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.dto.*;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.LearningPack;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.entity.ValidationReport;
import com.systemdesigndaily.repository.ValidationReportRepository;
import com.systemdesigndaily.service.*;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Optional;

@RestController
@RequestMapping("/today")
@Tag(name = "Daily", description = "Daily article pick")
public class DailyController {

    private final DailySelectionService dailySelectionService;
    private final ArticleService articleService;
    private final LearningPackService learningPackService;
    private final TermExplorerService termExplorerService;
    private final ValidationReportRepository validationReportRepository;
    private final AuthService authService;
    private final ObjectMapper objectMapper;

    public DailyController(DailySelectionService dailySelectionService,
                           ArticleService articleService,
                           LearningPackService learningPackService,
                           TermExplorerService termExplorerService,
                           ValidationReportRepository validationReportRepository,
                           AuthService authService,
                           ObjectMapper objectMapper) {
        this.dailySelectionService = dailySelectionService;
        this.articleService = articleService;
        this.learningPackService = learningPackService;
        this.termExplorerService = termExplorerService;
        this.validationReportRepository = validationReportRepository;
        this.authService = authService;
        this.objectMapper = objectMapper;
    }

    @GetMapping
    @Operation(summary = "Get today's daily article pick with learning pack")
    public ResponseEntity<TodayResponse> getToday(@AuthenticationPrincipal UserDetails principal) {
        if (principal == null) {
            return ResponseEntity.status(org.springframework.http.HttpStatus.UNAUTHORIZED).build();
        }
        User user = authService.getCurrentUser(principal);

        Optional<Article> articleOpt = dailySelectionService.selectDailyArticle(user.getId());
        if (articleOpt.isEmpty()) {
            return ResponseEntity.noContent().build();
        }

        Article article = articleOpt.get();
        ArticleDTO articleDTO = articleService.getArticleWithDetails(article.getId(), user.getId());

        // Get learning pack
        JsonNode learningPackJson = null;
        Optional<LearningPack> pack = learningPackService.getLatestPack(article.getId());
        if (pack.isPresent()) {
            try {
                learningPackJson = objectMapper.readTree(pack.get().getPackJson());
            } catch (Exception e) {
                // Ignore parse errors
            }
        }

        // Get validation report
        ValidationReportDTO validationReportDTO = null;
        Optional<ValidationReport> report = validationReportRepository
                .findTopByArticleIdOrderByGeneratedAtDesc(article.getId());
        if (report.isPresent()) {
            ValidationReport vr = report.get();
            JsonNode issues = null;
            try {
                if (vr.getIssuesJson() != null) {
                    issues = objectMapper.readTree(vr.getIssuesJson());
                }
            } catch (Exception e) {
                // Ignore
            }
            validationReportDTO = new ValidationReportDTO(
                    vr.getStatus(),
                    vr.getScoreFaithfulness(),
                    vr.getScoreCoverage(),
                    vr.getScoreClarity(),
                    issues
            );
        }

        // Get term mentions
        List<TermMentionDTO> terms = termExplorerService.detectTerms(article.getId());

        return ResponseEntity.ok(new TodayResponse(
                articleDTO,
                learningPackJson,
                validationReportDTO,
                terms != null ? terms : Collections.emptyList()
        ));
    }
}
