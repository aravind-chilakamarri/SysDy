package com.systemdesigndaily;

import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.entity.Source;
import com.systemdesigndaily.entity.UserRead;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.repository.UserReadRepository;
import com.systemdesigndaily.service.DailySelectionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DailySelectionServiceTest {

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private UserReadRepository userReadRepository;

    private DailySelectionService dailySelectionService;

    @BeforeEach
    void setUp() {
        dailySelectionService = new DailySelectionService(articleRepository, userReadRepository);
    }

    @Test
    void computeScore_shouldFavorHighWeightSources() {
        Source highWeightSource = Source.builder().id(UUID.randomUUID()).name("Netflix").weight(10).build();
        Source lowWeightSource = Source.builder().id(UUID.randomUUID()).name("Unknown").weight(3).build();

        Article highWeight = Article.builder()
                .id(UUID.randomUUID())
                .title("Some Article")
                .source(highWeightSource)
                .publishedAt(LocalDateTime.now().minusDays(1))
                .wordCount(1500)
                .build();

        Article lowWeight = Article.builder()
                .id(UUID.randomUUID())
                .title("Some Article")
                .source(lowWeightSource)
                .publishedAt(LocalDateTime.now().minusDays(1))
                .wordCount(1500)
                .build();

        double highScore = dailySelectionService.computeScore(highWeight, Collections.emptyList());
        double lowScore = dailySelectionService.computeScore(lowWeight, Collections.emptyList());

        assertTrue(highScore > lowScore, "Higher weight source should score higher");
    }

    @Test
    void computeScore_shouldFavorRecentArticles() {
        Source source = Source.builder().id(UUID.randomUUID()).name("Netflix").weight(8).build();

        Article recent = Article.builder()
                .id(UUID.randomUUID())
                .title("Recent Article")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(1))
                .wordCount(1500)
                .build();

        Article old = Article.builder()
                .id(UUID.randomUUID())
                .title("Old Article")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(25))
                .wordCount(1500)
                .build();

        double recentScore = dailySelectionService.computeScore(recent, Collections.emptyList());
        double oldScore = dailySelectionService.computeScore(old, Collections.emptyList());

        assertTrue(recentScore > oldScore, "Recent article should score higher");
    }

    @Test
    void computeScore_shouldFavorIdealWordCount() {
        Source source = Source.builder().id(UUID.randomUUID()).name("Netflix").weight(8).build();

        Article ideal = Article.builder()
                .id(UUID.randomUUID())
                .title("Good Article")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(5))
                .wordCount(2000)
                .build();

        Article tooShort = Article.builder()
                .id(UUID.randomUUID())
                .title("Short Article")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(5))
                .wordCount(100)
                .build();

        double idealScore = dailySelectionService.computeScore(ideal, Collections.emptyList());
        double shortScore = dailySelectionService.computeScore(tooShort, Collections.emptyList());

        assertTrue(idealScore > shortScore, "Ideal word count should score higher");
    }

    @Test
    void computeScore_shouldBoostSystemDesignKeywords() {
        Source source = Source.builder().id(UUID.randomUUID()).name("Netflix").weight(8).build();

        Article withKeywords = Article.builder()
                .id(UUID.randomUUID())
                .title("Distributed Caching with Microservices and Load Balancing")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(5))
                .wordCount(1500)
                .build();

        Article withoutKeywords = Article.builder()
                .id(UUID.randomUUID())
                .title("How We Built Our New Office Space")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(5))
                .wordCount(1500)
                .build();

        double keywordScore = dailySelectionService.computeScore(withKeywords, Collections.emptyList());
        double noKeywordScore = dailySelectionService.computeScore(withoutKeywords, Collections.emptyList());

        assertTrue(keywordScore > noKeywordScore, "Articles with system design keywords should score higher");
    }

    @Test
    void computeScore_shouldPenalizeRecentlyReadSources() {
        Source source = Source.builder().id(UUID.randomUUID()).name("Netflix").weight(8).build();

        Article article = Article.builder()
                .id(UUID.randomUUID())
                .title("Some Article")
                .source(source)
                .publishedAt(LocalDateTime.now().minusDays(2))
                .wordCount(1500)
                .build();

        // Without recent reads
        double scoreNoRecent = dailySelectionService.computeScore(article, Collections.emptyList());

        // With recent reads from same source
        UUID recentArticleId = UUID.randomUUID();
        Article recentArticle = Article.builder()
                .id(recentArticleId)
                .source(source)
                .title("Recent Read")
                .build();

        when(articleRepository.findByIdIn(List.of(recentArticleId))).thenReturn(List.of(recentArticle));

        double scoreWithRecent = dailySelectionService.computeScore(article, List.of(recentArticleId));

        assertTrue(scoreNoRecent > scoreWithRecent, "Articles from recently-read sources should be penalized");
    }

    @Test
    void selectDailyArticle_shouldReturnEmptyWhenNoCandidates() {
        UUID userId = UUID.randomUUID();
        when(articleRepository.findUnreadProcessedArticles(userId)).thenReturn(Collections.emptyList());

        Optional<Article> result = dailySelectionService.selectDailyArticle(userId);

        assertTrue(result.isEmpty());
    }

    @Test
    void selectDailyArticle_shouldReturnBestArticle() {
        UUID userId = UUID.randomUUID();
        Source highWeight = Source.builder().id(UUID.randomUUID()).name("Netflix").weight(10).build();
        Source lowWeight = Source.builder().id(UUID.randomUUID()).name("Unknown").weight(2).build();

        Article best = Article.builder()
                .id(UUID.randomUUID())
                .title("Distributed Systems Architecture")
                .source(highWeight)
                .publishedAt(LocalDateTime.now().minusDays(1))
                .wordCount(2000)
                .status(ArticleStatus.PROCESSED)
                .build();

        Article worse = Article.builder()
                .id(UUID.randomUUID())
                .title("Random Blog Post")
                .source(lowWeight)
                .publishedAt(LocalDateTime.now().minusDays(20))
                .wordCount(300)
                .status(ArticleStatus.PROCESSED)
                .build();

        when(articleRepository.findUnreadProcessedArticles(userId)).thenReturn(List.of(best, worse));
        when(userReadRepository.findByUserId(userId)).thenReturn(Collections.emptyList());

        Optional<Article> result = dailySelectionService.selectDailyArticle(userId);

        assertTrue(result.isPresent());
        assertEquals(best.getId(), result.get().getId());
    }
}
