package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.entity.Article;
import com.systemdesigndaily.entity.ArticleStatus;
import com.systemdesigndaily.repository.ArticleRepository;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.select.Elements;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.util.HexFormat;
import java.util.UUID;

@Service
public class ExtractionService {

    private static final Logger log = LoggerFactory.getLogger(ExtractionService.class);
    private static final int MIN_WORD_COUNT = 100;
    private static final int FETCH_TIMEOUT_MS = 20_000;

    // Use a real browser User-Agent so sites serve full HTML instead of JS shell
    private static final String USER_AGENT =
            "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";

    private final ArticleRepository articleRepository;
    private final ObjectMapper objectMapper;

    public ExtractionService(ArticleRepository articleRepository, ObjectMapper objectMapper) {
        this.articleRepository = articleRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public String extractArticle(UUID articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        try {
            log.info("Extracting article: {} ({})", article.getTitle(), article.getCanonicalUrl());

            Document doc = Jsoup.connect(article.getCanonicalUrl())
                    .timeout(FETCH_TIMEOUT_MS)
                    .userAgent(USER_AGENT)
                    .followRedirects(true)
                    .referrer("https://www.google.com/")
                    .get();

            // Extract main content — try embedded JSON first (for JS-rendered sites),
            // then fall back to DOM extraction
            String content = extractMainContent(doc);

            // Quality check
            int wordCount = content.split("\\s+").length;
            if (wordCount < MIN_WORD_COUNT) {
                log.warn("Article {} has only {} words (min {}), marking as FAILED",
                        articleId, wordCount, MIN_WORD_COUNT);
                article.setStatus(ArticleStatus.FAILED);
                articleRepository.save(article);
                return null;
            }

            // Compute content hash
            String contentHash = sha256(content);

            // Update article
            article.setContentHash(contentHash);
            article.setWordCount(wordCount);
            article.setFetchedAt(LocalDateTime.now());
            article.setStatus(ArticleStatus.EXTRACTED);
            articleRepository.save(article);

            log.info("Extracted article {}: {} words, hash={}", articleId, wordCount, contentHash.substring(0, 12));
            return content;

        } catch (Exception e) {
            log.error("Failed to extract article {}: {}", articleId, e.getMessage(), e);
            article.setStatus(ArticleStatus.FAILED);
            articleRepository.save(article);
            return null;
        }
    }

    /**
     * Multi-strategy content extraction.
     * 1. Try embedded JSON (Next.js __NEXT_DATA__, JSON-LD)
     * 2. Try DOM-based readability approach
     * 3. Fallback to meta description + title
     */
    private String extractMainContent(Document doc) {
        // Strategy 1: Try __NEXT_DATA__ (Next.js sites like GitHub Blog, Vercel, etc.)
        String nextData = extractFromNextData(doc);
        if (nextData != null && nextData.split("\\s+").length >= MIN_WORD_COUNT) {
            log.info("Extracted content via __NEXT_DATA__");
            return nextData;
        }

        // Strategy 2: Try JSON-LD structured data
        String jsonLd = extractFromJsonLd(doc);
        if (jsonLd != null && jsonLd.split("\\s+").length >= MIN_WORD_COUNT) {
            log.info("Extracted content via JSON-LD");
            return jsonLd;
        }

        // Strategy 3: DOM-based extraction
        String domContent = extractFromDom(doc);
        if (domContent != null && domContent.split("\\s+").length >= MIN_WORD_COUNT) {
            log.info("Extracted content via DOM");
            return domContent;
        }

        // Strategy 4: Collect all meta/og descriptions + title as minimal content
        String metaContent = extractFromMeta(doc);
        if (metaContent != null && !metaContent.isBlank()) {
            log.info("Extracted content via meta tags (minimal)");
            return metaContent;
        }

        return domContent != null ? domContent : "";
    }

    private String extractFromNextData(Document doc) {
        try {
            Element scriptEl = doc.selectFirst("script#__NEXT_DATA__");
            if (scriptEl == null) return null;

            JsonNode root = objectMapper.readTree(scriptEl.data());
            // Walk through common paths for article content
            StringBuilder sb = new StringBuilder();
            collectTextFields(root, sb, 0);
            String result = sb.toString().trim();
            return result.isEmpty() ? null : result;
        } catch (Exception e) {
            log.debug("Could not parse __NEXT_DATA__: {}", e.getMessage());
            return null;
        }
    }

    /** Recursively collect text fields from JSON that look like article content. */
    private void collectTextFields(JsonNode node, StringBuilder sb, int depth) {
        if (depth > 15 || sb.length() > 50000) return;

        if (node.isTextual()) {
            String text = node.asText().trim();
            // Only collect substantial text (not short IDs, URLs, etc.)
            if (text.length() > 80 && !text.startsWith("http") && !text.startsWith("{")) {
                sb.append(text).append("\n\n");
            }
        } else if (node.isArray()) {
            for (JsonNode child : node) {
                collectTextFields(child, sb, depth + 1);
            }
        } else if (node.isObject()) {
            // Prioritize known content field names
            String[] contentFields = {"content", "body", "html", "text", "markdown",
                    "rawContent", "bodyHtml", "bodyText", "description", "excerpt"};
            for (String field : contentFields) {
                if (node.has(field)) {
                    JsonNode val = node.get(field);
                    if (val.isTextual()) {
                        String text = val.asText().trim();
                        // Strip HTML tags if present
                        if (text.contains("<") && text.contains(">")) {
                            text = Jsoup.parse(text).text();
                        }
                        if (text.length() > 50) {
                            sb.append(text).append("\n\n");
                        }
                    }
                }
            }
            // Recurse into child objects
            var fields = node.fields();
            while (fields.hasNext()) {
                var entry = fields.next();
                collectTextFields(entry.getValue(), sb, depth + 1);
            }
        }
    }

    private String extractFromJsonLd(Document doc) {
        try {
            Elements scripts = doc.select("script[type=application/ld+json]");
            for (Element script : scripts) {
                JsonNode root = objectMapper.readTree(script.data());
                // Look for articleBody
                if (root.has("articleBody")) {
                    String body = root.get("articleBody").asText();
                    if (body != null && body.split("\\s+").length >= MIN_WORD_COUNT) {
                        return body;
                    }
                }
                // Check @graph array
                if (root.has("@graph")) {
                    for (JsonNode item : root.get("@graph")) {
                        if (item.has("articleBody")) {
                            return item.get("articleBody").asText();
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Could not parse JSON-LD: {}", e.getMessage());
        }
        return null;
    }

    private String extractFromDom(Document doc) {
        // Remove unwanted elements (on a clone so we don't break other extractors)
        Document clean = doc.clone();
        clean.select("nav, header, footer, aside, script, style, noscript, .sidebar, .nav, .menu, " +
                ".advertisement, .ad, .social-share, .comments, .related-posts, " +
                "[aria-hidden=true], .visually-hidden").remove();

        // Try article tag first
        Elements articles = clean.select("article");
        if (!articles.isEmpty()) {
            String text = cleanText(articles.first());
            if (text.split("\\s+").length >= MIN_WORD_COUNT) return text;
        }

        // Try main tag
        Elements mains = clean.select("main");
        if (!mains.isEmpty()) {
            String text = cleanText(mains.first());
            if (text.split("\\s+").length >= MIN_WORD_COUNT) return text;
        }

        // Try common content selectors
        String[] contentSelectors = {
                ".post-content", ".article-content", ".entry-content",
                ".content-body", ".post-body", "[role=main]",
                "#content", ".content", ".prose", ".markdown-body",
                ".blog-post", ".post", ".article-body"
        };
        for (String selector : contentSelectors) {
            Elements elements = clean.select(selector);
            if (!elements.isEmpty()) {
                String text = cleanText(elements.first());
                if (text.split("\\s+").length >= MIN_WORD_COUNT) {
                    return text;
                }
            }
        }

        // Fallback: find the element with the most text
        Element bestBlock = null;
        int maxLen = 0;
        for (Element el : clean.select("div, section")) {
            String text = el.text();
            if (text.length() > maxLen) {
                maxLen = text.length();
                bestBlock = el;
            }
        }

        if (bestBlock != null) {
            return cleanText(bestBlock);
        }

        // Last resort: body text
        return clean.body() != null ? clean.body().text() : "";
    }

    private String extractFromMeta(Document doc) {
        StringBuilder sb = new StringBuilder();

        // Title
        String title = doc.title();
        if (title != null && !title.isBlank()) {
            sb.append(title).append("\n\n");
        }

        // Meta description
        Element metaDesc = doc.selectFirst("meta[name=description]");
        if (metaDesc != null) {
            String desc = metaDesc.attr("content");
            if (desc != null && !desc.isBlank()) {
                sb.append(desc).append("\n\n");
            }
        }

        // OG description
        Element ogDesc = doc.selectFirst("meta[property=og:description]");
        if (ogDesc != null) {
            String desc = ogDesc.attr("content");
            if (desc != null && !desc.isBlank() && !sb.toString().contains(desc)) {
                sb.append(desc).append("\n\n");
            }
        }

        // Twitter description
        Element twitterDesc = doc.selectFirst("meta[name=twitter:description]");
        if (twitterDesc != null) {
            String desc = twitterDesc.attr("content");
            if (desc != null && !desc.isBlank() && !sb.toString().contains(desc)) {
                sb.append(desc).append("\n\n");
            }
        }

        return sb.toString().trim();
    }

    private String cleanText(Element element) {
        // Get text with paragraph breaks preserved
        StringBuilder sb = new StringBuilder();
        for (Element el : element.select("p, h1, h2, h3, h4, h5, h6, li, blockquote, pre")) {
            String text = el.text().trim();
            if (!text.isEmpty()) {
                sb.append(text).append("\n\n");
            }
        }

        String result = sb.toString().trim();
        if (result.isEmpty()) {
            result = element.text();
        }
        return result;
    }

    private String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (Exception e) {
            throw new RuntimeException("SHA-256 not available", e);
        }
    }
}
