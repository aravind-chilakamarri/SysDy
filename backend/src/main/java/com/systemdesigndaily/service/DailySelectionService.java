package com.systemdesigndaily.service;

import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.UserRead;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.repository.UserReadRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;

@Service
public class DailySelectionService {

    private static final Logger log = LoggerFactory.getLogger(DailySelectionService.class);

    // System design keywords for relevance scoring
    private static final Set<String> SYSTEMS_KEYWORDS = Set.of(
            "distributed", "scalability", "availability", "consistency", "partition",
            "replication", "sharding", "load balancing", "caching", "microservices",
            "event-driven", "message queue", "consensus", "raft", "paxos",
            "cap theorem", "eventual consistency", "circuit breaker", "rate limiting",
            "database", "latency", "throughput", "fault tolerance", "resilience",
            "architecture", "system design", "infrastructure", "deployment", "kubernetes",
            "containerization", "service mesh", "api gateway", "cdn", "dns"
    );

    private final ArticleRepository articleRepository;
    private final UserReadRepository userReadRepository;

    public DailySelectionService(ArticleRepository articleRepository,
                                 UserReadRepository userReadRepository) {
        this.articleRepository = articleRepository;
        this.userReadRepository = userReadRepository;
    }

    @Transactional(readOnly = true)
    public Optional<Article> selectDailyArticle(UUID userId) {
        // Prefer PROCESSED articles, but include NEW (from ingestion) so something appears
        List<Article> candidates = articleRepository.findUnreadArticlesAnyStatus(userId);

        if (candidates.isEmpty()) {
            log.info("No unread articles available for user {}", userId);
            return Optional.empty();
        }

        // Score and rank candidates
        Article best = null;
        double bestScore = Double.NEGATIVE_INFINITY;

        List<UUID> recentArticleIds = getRecentlyReadArticleIds(userId, 7);

        for (Article article : candidates) {
            double score = computeScore(article, recentArticleIds);
            log.debug("Article '{}' score: {}", article.getTitle(), score);

            if (score > bestScore) {
                bestScore = score;
                best = article;
            }
        }

        if (best != null) {
            log.info("Selected daily article for user {}: '{}' (score: {})",
                    userId, best.getTitle(), bestScore);
        }

        return Optional.ofNullable(best);
    }

    public double computeScore(Article article, List<UUID> recentArticleIds) {
        double score = 0.0;

        // Factor 1: Source weight (0-10 points)
        if (article.getSource() != null) {
            score += article.getSource().getWeight();
        }

        // Factor 2: Recency (0-5 points, decays over 30 days)
        if (article.getPublishedAt() != null) {
            long daysSincePublished = ChronoUnit.DAYS.between(article.getPublishedAt(), LocalDateTime.now());
            double recencyScore = Math.max(0, 5.0 * (1.0 - daysSincePublished / 30.0));
            score += recencyScore;
        }

        // Factor 3: Word count sweet spot (0-3 points, ideal: 1000-3000 words)
        if (article.getWordCount() != null) {
            int wc = article.getWordCount();
            if (wc >= 1000 && wc <= 3000) {
                score += 3.0;
            } else if (wc >= 500 && wc <= 5000) {
                score += 1.5;
            } else {
                score += 0.5;
            }
        }

        // Factor 4: Systems design keyword relevance (0-5 points)
        String titleLower = article.getTitle().toLowerCase();
        long keywordCount = SYSTEMS_KEYWORDS.stream()
                .filter(titleLower::contains)
                .count();
        score += Math.min(5.0, keywordCount * 1.5);

        // Factor 5: Novelty - penalize if source was recently read (0 to -3 points)
        if (article.getSource() != null && !recentArticleIds.isEmpty()) {
            // Check if we recently read from the same source
            List<Article> recentArticles = articleRepository.findByIdIn(recentArticleIds);
            long sameSourceCount = recentArticles.stream()
                    .filter(a -> a.getSource() != null &&
                            a.getSource().getId().equals(article.getSource().getId()))
                    .count();
            score -= sameSourceCount * 1.0;
        }

        return score;
    }

    private List<UUID> getRecentlyReadArticleIds(UUID userId, int days) {
        LocalDateTime since = LocalDateTime.now().minusDays(days);
        return userReadRepository.findByUserId(userId).stream()
                .filter(ur -> ur.getReadAt().isAfter(since))
                .map(UserRead::getArticleId)
                .toList();
    }

    @Scheduled(cron = "${app.daily-selection-cron}")
    public void scheduledDailySelection() {
        log.info("Running scheduled daily selection (no-op: requires user context)");
        // In production, this would iterate over active users
        // or pre-compute daily picks
    }
}
