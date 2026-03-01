package com.systemdesigndaily.service;

import com.systemdesigndaily.dto.ArticleDTO;
import com.systemdesigndaily.dto.ArticleSummaryDTO;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.entity.UserRead;
import com.systemdesigndaily.entity.ValidationReport;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.repository.UserReadRepository;
import com.systemdesigndaily.repository.ValidationReportRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class ArticleService {

    private static final Logger log = LoggerFactory.getLogger(ArticleService.class);

    private final ArticleRepository articleRepository;
    private final UserReadRepository userReadRepository;
    private final ValidationReportRepository validationReportRepository;

    public ArticleService(ArticleRepository articleRepository,
                          UserReadRepository userReadRepository,
                          ValidationReportRepository validationReportRepository) {
        this.articleRepository = articleRepository;
        this.userReadRepository = userReadRepository;
        this.validationReportRepository = validationReportRepository;
    }

    public Article getArticle(UUID id) {
        return articleRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + id));
    }

    @Transactional(readOnly = true)
    public List<ArticleSummaryDTO> getArticles(UUID userId, String status, String query, int page, int size) {
        PageRequest pageRequest = PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "publishedAt"));
        String q = (query != null && !query.isBlank()) ? query.trim() : null;

        Page<Article> articles;
        if ("unread".equalsIgnoreCase(status)) {
            articles = (q != null)
                    ? articleRepository.findUnreadByUserWithQuery(userId, q, pageRequest)
                    : articleRepository.findUnreadByUser(userId, pageRequest);
        } else if ("read".equalsIgnoreCase(status)) {
            articles = (q != null)
                    ? articleRepository.findReadByUserWithQuery(userId, q, pageRequest)
                    : articleRepository.findReadByUser(userId, pageRequest);
        } else if (q != null) {
            articles = articleRepository.searchByTitle(q, pageRequest);
        } else {
            articles = articleRepository.findAll(pageRequest);
        }

        return articles.getContent().stream()
                .map(article -> new ArticleSummaryDTO(
                        article.getId(),
                        article.getTitle(),
                        article.getSource() != null ? article.getSource().getName() : null,
                        article.getPublishedAt(),
                        article.getStatus().name(),
                        userId != null && userReadRepository.existsByUserIdAndArticleId(userId, article.getId())
                ))
                .toList();
    }

    @Transactional
    public void markAsRead(UUID userId, UUID articleId) {
        if (!userReadRepository.existsByUserIdAndArticleId(userId, articleId)) {
            UserRead userRead = UserRead.builder()
                    .userId(userId)
                    .articleId(articleId)
                    .status("READ")
                    .readAt(LocalDateTime.now())
                    .build();
            userReadRepository.save(userRead);
            log.info("Marked article {} as read for user {}", articleId, userId);
        }
    }

    @Transactional(readOnly = true)
    public ArticleDTO getArticleWithDetails(UUID articleId, UUID userId) {
        Article article = articleRepository.findByIdWithSource(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));
        boolean isRead = userId != null && userReadRepository.existsByUserIdAndArticleId(userId, articleId);

        // Verification scores from LLM are 0.0–1.0; expose as 0–100 for the UI
        Double groundedScore = null;
        Optional<ValidationReport> report = validationReportRepository.findTopByArticleIdOrderByGeneratedAtDesc(articleId);
        if (report.isPresent()) {
            ValidationReport vr = report.get();
            if (vr.getScoreFaithfulness() != null && vr.getScoreCoverage() != null && vr.getScoreClarity() != null) {
                double avg = (vr.getScoreFaithfulness() + vr.getScoreCoverage() + vr.getScoreClarity()) / 3.0;
                groundedScore = Math.round(avg * 1000.0) / 10.0; // 0–100, one decimal
            }
        }

        return new ArticleDTO(
                article.getId(),
                article.getSource() != null ? article.getSource().getId() : null,
                article.getSource() != null ? article.getSource().getName() : null,
                article.getTitle(),
                article.getAuthor(),
                article.getPublishedAt(),
                article.getCanonicalUrl(),
                article.getStatus().name(),
                isRead,
                groundedScore
        );
    }
}
