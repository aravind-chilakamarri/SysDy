package com.systemdesigndaily.pipeline;

import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.service.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Orchestrates the full processing pipeline for an article:
 * extract -> chunk -> embed -> learning pack -> verify -> terms -> quiz -> flashcards
 */
@Component
public class ArticlePipeline {

    private static final Logger log = LoggerFactory.getLogger(ArticlePipeline.class);

    private final ArticleRepository articleRepository;
    private final ExtractionService extractionService;
    private final ChunkingService chunkingService;
    private final EmbeddingService embeddingService;
    private final LearningPackService learningPackService;
    private final VerificationService verificationService;
    private final TermExplorerService termExplorerService;
    private final QuizService quizService;

    public ArticlePipeline(ArticleRepository articleRepository,
                           ExtractionService extractionService,
                           ChunkingService chunkingService,
                           EmbeddingService embeddingService,
                           LearningPackService learningPackService,
                           VerificationService verificationService,
                           TermExplorerService termExplorerService,
                           QuizService quizService) {
        this.articleRepository = articleRepository;
        this.extractionService = extractionService;
        this.chunkingService = chunkingService;
        this.embeddingService = embeddingService;
        this.learningPackService = learningPackService;
        this.verificationService = verificationService;
        this.termExplorerService = termExplorerService;
        this.quizService = quizService;
    }

    public void processArticle(UUID articleId) {
        log.info("Starting pipeline for article {}", articleId);
        long start = System.currentTimeMillis();

        try {
            // Step 1: Extract content
            updateStatus(articleId, ArticleStatus.EXTRACTING);
            log.info("[Pipeline] Step 1/7: Extracting article {}", articleId);
            String content = extractionService.extractArticle(articleId);
            if (content == null) {
                log.warn("Extraction failed for article {}, stopping pipeline", articleId);
                return;
            }

            // Step 2: Chunk content
            updateStatus(articleId, ArticleStatus.CHUNKING);
            log.info("[Pipeline] Step 2/7: Chunking article {}", articleId);
            chunkingService.chunkArticle(articleId, content);

            // Step 3: Generate embeddings
            updateStatus(articleId, ArticleStatus.EMBEDDING);
            log.info("[Pipeline] Step 3/7: Generating embeddings for article {}", articleId);
            embeddingService.generateEmbeddings(articleId);

            // Step 4: Generate learning pack
            updateStatus(articleId, ArticleStatus.GENERATING_PACK);
            log.info("[Pipeline] Step 4/7: Generating learning pack for article {}", articleId);
            learningPackService.generateLearningPack(articleId);

            // Step 5: Verify learning pack
            updateStatus(articleId, ArticleStatus.VERIFYING);
            log.info("[Pipeline] Step 5/7: Verifying learning pack for article {}", articleId);
            verificationService.verifyLearningPack(articleId);

            // Step 6: Detect terms
            updateStatus(articleId, ArticleStatus.DETECTING_TERMS);
            log.info("[Pipeline] Step 6/7: Detecting terms for article {}", articleId);
            termExplorerService.detectTerms(articleId);

            // Step 7: Generate quiz
            updateStatus(articleId, ArticleStatus.GENERATING_QUIZ);
            log.info("[Pipeline] Step 7/7: Generating quiz for article {}", articleId);
            quizService.generateQuiz(articleId);

            // Mark as processed
            updateStatus(articleId, ArticleStatus.PROCESSED);

            long elapsed = System.currentTimeMillis() - start;
            log.info("Pipeline completed for article {} in {}ms", articleId, elapsed);

        } catch (Exception e) {
            log.error("Pipeline failed for article {}: {}", articleId, e.getMessage(), e);
            updateStatus(articleId, ArticleStatus.FAILED);
        }
    }

    @Transactional
    private void updateStatus(UUID articleId, ArticleStatus status) {
        articleRepository.findById(articleId).ifPresent(article -> {
            article.setStatus(status);
            articleRepository.save(article);
        });
    }
}
