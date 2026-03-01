package com.systemdesigndaily;

import com.systemdesigndaily.config.AppConfig;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleChunk;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.repository.ArticleChunkRepository;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.service.ChunkingService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ChunkingServiceTest {

    @Mock
    private ArticleRepository articleRepository;

    @Mock
    private ArticleChunkRepository articleChunkRepository;

    private ChunkingService chunkingService;
    private AppConfig.AppProperties appProperties;

    @BeforeEach
    void setUp() {
        appProperties = new AppConfig.AppProperties();
        appProperties.setChunkSize(700);
        appProperties.setChunkOverlap(100);
        chunkingService = new ChunkingService(articleRepository, articleChunkRepository, appProperties);
    }

    @Test
    void splitSentences_shouldSplitOnPeriods() {
        String text = "This is sentence one. This is sentence two. And sentence three.";
        List<String> sentences = chunkingService.splitSentences(text);

        assertEquals(3, sentences.size());
        assertTrue(sentences.get(0).contains("sentence one"));
        assertTrue(sentences.get(1).contains("sentence two"));
        assertTrue(sentences.get(2).contains("sentence three"));
    }

    @Test
    void splitSentences_shouldHandleQuestionMarksAndExclamation() {
        String text = "What happened? It was amazing! Then it ended.";
        List<String> sentences = chunkingService.splitSentences(text);

        assertEquals(3, sentences.size());
    }

    @Test
    void splitSentences_shouldHandleEmptyString() {
        List<String> sentences = chunkingService.splitSentences("");
        assertTrue(sentences.isEmpty());
    }

    @Test
    void estimateTokens_shouldReturnApproximateCount() {
        // ~4 chars per token
        String text = "This is a test sentence with about forty characters.";
        int tokens = chunkingService.estimateTokens(text);

        assertTrue(tokens > 0);
        assertTrue(tokens < text.length()); // Should be fewer tokens than characters
    }

    @Test
    void chunkArticle_shouldCreateChunks() {
        UUID articleId = UUID.randomUUID();
        Article article = Article.builder()
                .id(articleId)
                .title("Test Article")
                .status(ArticleStatus.EXTRACTED)
                .build();

        when(articleRepository.findById(articleId)).thenReturn(Optional.of(article));
        when(articleChunkRepository.save(any(ArticleChunk.class))).thenAnswer(invocation -> {
            ArticleChunk chunk = invocation.getArgument(0);
            chunk.setId(UUID.randomUUID());
            return chunk;
        });
        when(articleRepository.save(any(Article.class))).thenReturn(article);

        // Generate content with multiple sentences (~100 words each)
        StringBuilder content = new StringBuilder();
        for (int i = 0; i < 20; i++) {
            content.append("This is sentence number ").append(i)
                    .append(" with some additional words to make it longer and more realistic. ");
        }

        List<ArticleChunk> chunks = chunkingService.chunkArticle(articleId, content.toString());

        assertFalse(chunks.isEmpty());
        verify(articleChunkRepository, atLeastOnce()).save(any(ArticleChunk.class));

        // Verify article status was updated
        ArgumentCaptor<Article> articleCaptor = ArgumentCaptor.forClass(Article.class);
        verify(articleRepository).save(articleCaptor.capture());
        assertEquals(ArticleStatus.CHUNKED, articleCaptor.getValue().getStatus());
    }

    @Test
    void chunkArticle_shouldRespectChunkSize() {
        appProperties.setChunkSize(50); // Small chunk size for testing
        appProperties.setChunkOverlap(10);

        UUID articleId = UUID.randomUUID();
        Article article = Article.builder()
                .id(articleId)
                .title("Test Article")
                .status(ArticleStatus.EXTRACTED)
                .build();

        when(articleRepository.findById(articleId)).thenReturn(Optional.of(article));
        when(articleChunkRepository.save(any(ArticleChunk.class))).thenAnswer(invocation -> {
            ArticleChunk chunk = invocation.getArgument(0);
            chunk.setId(UUID.randomUUID());
            return chunk;
        });
        when(articleRepository.save(any(Article.class))).thenReturn(article);

        String content = "First sentence here. Second sentence here. Third sentence here. " +
                "Fourth sentence here. Fifth sentence here. Sixth sentence here. " +
                "Seventh sentence here. Eighth sentence here. Ninth sentence here. " +
                "Tenth sentence with more words to ensure we have enough content. ";

        List<ArticleChunk> chunks = chunkingService.chunkArticle(articleId, content);

        // With small chunk size, we should get multiple chunks
        assertTrue(chunks.size() > 1, "Expected multiple chunks but got " + chunks.size());
    }

    @Test
    void chunkArticle_shouldThrowForMissingArticle() {
        UUID articleId = UUID.randomUUID();
        when(articleRepository.findById(articleId)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> chunkingService.chunkArticle(articleId, "some content"));
    }
}
