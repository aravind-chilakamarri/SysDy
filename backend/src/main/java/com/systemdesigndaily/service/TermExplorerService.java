package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.dto.TermDTO;
import com.systemdesigndaily.dto.TermMentionDTO;
import com.systemdesigndaily.entity.*;
import com.systemdesigndaily.llm.LlmClient;
import com.systemdesigndaily.repository.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
public class TermExplorerService {

    private static final Logger log = LoggerFactory.getLogger(TermExplorerService.class);

    private final GlossaryTermRepository glossaryTermRepository;
    private final TermMentionRepository termMentionRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final ArticleRepository articleRepository;
    private final LlmClient llmClient;
    private final PromptService promptService;
    private final EmbeddingService embeddingService;
    private final ObjectMapper objectMapper;

    public TermExplorerService(GlossaryTermRepository glossaryTermRepository,
                               TermMentionRepository termMentionRepository,
                               ArticleChunkRepository articleChunkRepository,
                               ArticleRepository articleRepository,
                               LlmClient llmClient,
                               PromptService promptService,
                               EmbeddingService embeddingService,
                               ObjectMapper objectMapper) {
        this.glossaryTermRepository = glossaryTermRepository;
        this.termMentionRepository = termMentionRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.articleRepository = articleRepository;
        this.llmClient = llmClient;
        this.promptService = promptService;
        this.embeddingService = embeddingService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public List<TermMentionDTO> detectTerms(UUID articleId) {
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
        if (chunks.isEmpty()) {
            return Collections.emptyList();
        }

        String fullText = chunks.stream()
                .map(ArticleChunk::getText)
                .collect(Collectors.joining(" "));

        // Get all existing terms
        List<GlossaryTerm> allTerms = glossaryTermRepository.findAll();
        List<TermMentionDTO> mentions = new ArrayList<>();

        for (GlossaryTerm term : allTerms) {
            // Simple case-insensitive search for term mentions
            String lowerText = fullText.toLowerCase();
            String lowerTerm = term.getTerm().toLowerCase();

            int index = 0;
            while ((index = lowerText.indexOf(lowerTerm, index)) != -1) {
                TermMention mention = TermMention.builder()
                        .article(article)
                        .term(term)
                        .startOffset(index)
                        .endOffset(index + lowerTerm.length())
                        .build();
                termMentionRepository.save(mention);

                mentions.add(new TermMentionDTO(
                        term.getId(),
                        term.getTerm(),
                        index,
                        index + lowerTerm.length()
                ));

                index += lowerTerm.length();
            }
        }

        log.info("Detected {} term mentions in article {}", mentions.size(), articleId);
        return mentions;
    }

    public TermDTO getTermCard(UUID termId, UUID articleId) {
        GlossaryTerm term = glossaryTermRepository.findById(termId)
                .orElseThrow(() -> new IllegalArgumentException("Term not found: " + termId));

        String inArticleContext = null;
        if (articleId != null) {
            inArticleContext = generateTermContext(term.getTerm(), articleId);
        }

        List<String> examples = parseJsonArray(term.getExamplesJson());
        List<String> pitfalls = parseJsonArray(term.getPitfallsJson());
        List<String> canonicalRefs = parseJsonArray(term.getCanonicalRefsJson());

        return new TermDTO(
                term.getId(),
                term.getTerm(),
                term.getDefinitionShort(),
                term.getDefinitionLong(),
                inArticleContext,
                examples,
                pitfalls,
                Collections.emptyList(), // relatedTerms - could be computed
                canonicalRefs
        );
    }

    public String generateTermContext(String term, UUID articleId) {
        List<ArticleChunk> chunks = articleChunkRepository.findByArticleIdOrderByChunkIndex(articleId);
        if (chunks.isEmpty()) return null;

        // Find chunks mentioning the term
        String relevantContext = chunks.stream()
                .filter(c -> c.getText().toLowerCase().contains(term.toLowerCase()))
                .map(ArticleChunk::getText)
                .collect(Collectors.joining("\n\n"));

        if (relevantContext.isBlank()) {
            relevantContext = chunks.stream()
                    .limit(3)
                    .map(ArticleChunk::getText)
                    .collect(Collectors.joining("\n\n"));
        }

        String systemPrompt = promptService.render("term_context_generate.txt", Map.of(
                "term", term
        ));

        return llmClient.complete(systemPrompt, relevantContext);
    }

    private List<String> parseJsonArray(String json) {
        if (json == null || json.isBlank()) return Collections.emptyList();
        try {
            JsonNode node = objectMapper.readTree(json);
            if (node.isArray()) {
                List<String> result = new ArrayList<>();
                for (JsonNode element : node) {
                    result.add(element.asText());
                }
                return result;
            }
        } catch (Exception e) {
            log.warn("Failed to parse JSON array: {}", e.getMessage());
        }
        return Collections.emptyList();
    }
}
