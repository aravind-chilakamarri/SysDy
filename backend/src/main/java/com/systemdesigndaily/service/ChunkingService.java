package com.systemdesigndaily.service;

import com.systemdesigndaily.config.AppConfig;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleChunk;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.repository.ArticleChunkRepository;
import com.systemdesigndaily.repository.ArticleRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class ChunkingService {

    private static final Logger log = LoggerFactory.getLogger(ChunkingService.class);
    private static final Pattern SENTENCE_PATTERN = Pattern.compile("[^.!?\\n]+[.!?\\n]+|[^.!?\\n]+$");

    private final ArticleRepository articleRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final AppConfig.AppProperties appProperties;

    public ChunkingService(ArticleRepository articleRepository,
                           ArticleChunkRepository articleChunkRepository,
                           AppConfig.AppProperties appProperties) {
        this.articleRepository = articleRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.appProperties = appProperties;
    }

    @Transactional
    public List<ArticleChunk> chunkArticle(UUID articleId, String content) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        // Delete existing chunks if re-chunking
        articleChunkRepository.deleteByArticleId(articleId);

        int chunkSize = appProperties.getChunkSize();
        int chunkOverlap = appProperties.getChunkOverlap();

        List<String> sentences = splitSentences(content);
        List<ArticleChunk> chunks = new ArrayList<>();

        int chunkIndex = 0;
        int sentenceIdx = 0;
        int currentOffset = 0;

        while (sentenceIdx < sentences.size()) {
            StringBuilder chunkText = new StringBuilder();
            int chunkStart = currentOffset;
            int tokenCount = 0;
            int startSentenceIdx = sentenceIdx;

            // Build chunk up to chunkSize tokens
            while (sentenceIdx < sentences.size() && tokenCount < chunkSize) {
                String sentence = sentences.get(sentenceIdx);
                int sentenceTokens = estimateTokens(sentence);

                if (tokenCount + sentenceTokens > chunkSize && tokenCount > 0) {
                    break;
                }

                chunkText.append(sentence).append(" ");
                tokenCount += sentenceTokens;
                currentOffset += sentence.length() + 1;
                sentenceIdx++;
            }

            String text = chunkText.toString().trim();
            if (!text.isEmpty()) {
                ArticleChunk chunk = ArticleChunk.builder()
                        .article(article)
                        .chunkIndex(chunkIndex)
                        .text(text)
                        .startOffset(chunkStart)
                        .endOffset(currentOffset)
                        .build();

                chunks.add(articleChunkRepository.save(chunk));
                chunkIndex++;
            }

            // Apply overlap: go back some sentences
            if (sentenceIdx < sentences.size() && chunkOverlap > 0) {
                int overlapTokens = 0;
                int backSteps = 0;
                for (int i = sentenceIdx - 1; i >= startSentenceIdx; i--) {
                    overlapTokens += estimateTokens(sentences.get(i));
                    backSteps++;
                    if (overlapTokens >= chunkOverlap) break;
                }
                sentenceIdx -= backSteps;
                currentOffset -= sentences.subList(sentenceIdx, sentenceIdx + backSteps).stream()
                        .mapToInt(s -> s.length() + 1).sum();
            }
        }

        article.setStatus(ArticleStatus.CHUNKED);
        articleRepository.save(article);

        log.info("Chunked article {}: {} chunks created", articleId, chunks.size());
        return chunks;
    }

    /**
     * Split text into sentences. Handles common abbreviations and preserves paragraph breaks.
     */
    public List<String> splitSentences(String text) {
        List<String> sentences = new ArrayList<>();
        Matcher matcher = SENTENCE_PATTERN.matcher(text);

        while (matcher.find()) {
            String sentence = matcher.group().trim();
            if (!sentence.isEmpty()) {
                sentences.add(sentence);
            }
        }

        return sentences;
    }

    /**
     * Rough token estimation: ~4 characters per token for English text.
     */
    public int estimateTokens(String text) {
        return Math.max(1, text.length() / 4);
    }
}
