package com.systemdesigndaily.service;

import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.entity.Source;
import com.systemdesigndaily.repository.ArticleRepository;
import com.systemdesigndaily.repository.SourceRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Date;
import java.util.List;

@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final SourceRepository sourceRepository;
    private final ArticleRepository articleRepository;

    public IngestionService(SourceRepository sourceRepository,
                            ArticleRepository articleRepository) {
        this.sourceRepository = sourceRepository;
        this.articleRepository = articleRepository;
    }

    @Transactional
    public int refreshAllSources() {
        List<Source> enabledSources = sourceRepository.findByIsEnabledTrue();
        log.info("Starting ingestion for {} enabled sources", enabledSources.size());

        int totalNew = 0;
        for (Source source : enabledSources) {
            try {
                int count = fetchSource(source);
                totalNew += count;
                log.info("Source '{}': {} new articles ingested", source.getName(), count);
                // Rate limiting: sleep 1 second between sources
                Thread.sleep(1000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                log.warn("Ingestion interrupted");
                break;
            } catch (Exception e) {
                log.error("Failed to fetch source '{}': {}", source.getName(), e.getMessage(), e);
            }
        }

        log.info("Ingestion complete: {} new articles total", totalNew);
        return totalNew;
    }

    private int fetchSource(Source source) throws Exception {
        if (source.getRssUrl() == null || source.getRssUrl().isBlank()) {
            log.warn("Source '{}' has no RSS URL, skipping", source.getName());
            return 0;
        }

        SyndFeedInput input = new SyndFeedInput();
        SyndFeed feed = input.build(new XmlReader(URI.create(source.getRssUrl()).toURL()));

        int newCount = 0;
        for (SyndEntry entry : feed.getEntries()) {
            String link = entry.getLink();
            if (link == null || link.isBlank()) continue;

            // Check if article already exists
            if (articleRepository.findByCanonicalUrl(link).isPresent()) {
                continue;
            }

            LocalDateTime publishedAt = null;
            Date pubDate = entry.getPublishedDate();
            if (pubDate != null) {
                publishedAt = pubDate.toInstant().atZone(ZoneId.systemDefault()).toLocalDateTime();
            }

            Article article = Article.builder()
                    .source(source)
                    .title(entry.getTitle() != null ? entry.getTitle().trim() : "Untitled")
                    .author(entry.getAuthor())
                    .publishedAt(publishedAt)
                    .canonicalUrl(link)
                    .originalUrl(link)
                    .status(ArticleStatus.NEW)
                    .build();

            articleRepository.save(article);
            newCount++;
        }

        return newCount;
    }
}
