package com.systemdesigndaily.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.systemdesigndaily.dto.ChatMessageDTO;
import com.systemdesigndaily.dto.ChatThreadDTO;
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
public class ChatService {

    private static final Logger log = LoggerFactory.getLogger(ChatService.class);

    private final ChatThreadRepository chatThreadRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ArticleChunkRepository articleChunkRepository;
    private final ArticleRepository articleRepository;
    private final UserRepository userRepository;
    private final LlmClient llmClient;
    private final EmbeddingService embeddingService;
    private final PromptService promptService;
    private final ObjectMapper objectMapper;

    public ChatService(ChatThreadRepository chatThreadRepository,
                       ChatMessageRepository chatMessageRepository,
                       ArticleChunkRepository articleChunkRepository,
                       ArticleRepository articleRepository,
                       UserRepository userRepository,
                       LlmClient llmClient,
                       EmbeddingService embeddingService,
                       PromptService promptService,
                       ObjectMapper objectMapper) {
        this.chatThreadRepository = chatThreadRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.articleChunkRepository = articleChunkRepository;
        this.articleRepository = articleRepository;
        this.userRepository = userRepository;
        this.llmClient = llmClient;
        this.embeddingService = embeddingService;
        this.promptService = promptService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public ChatThread createThread(UUID userId, UUID articleId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("User not found: " + userId));
        Article article = articleRepository.findById(articleId)
                .orElseThrow(() -> new IllegalArgumentException("Article not found: " + articleId));

        ChatThread thread = ChatThread.builder()
                .user(user)
                .article(article)
                .build();

        return chatThreadRepository.save(thread);
    }

    public List<ChatThreadDTO> getThreads(UUID userId, UUID articleId) {
        List<ChatThread> threads;
        if (articleId != null) {
            threads = chatThreadRepository.findByUserIdAndArticleId(userId, articleId);
        } else {
            threads = chatThreadRepository.findByUserId(userId);
        }

        return threads.stream()
                .map(t -> new ChatThreadDTO(t.getId(), t.getArticle().getId(), t.getCreatedAt()))
                .toList();
    }

    @Transactional
    public ChatMessageDTO sendMessage(UUID threadId, String question, UUID userId) {
        ChatThread thread = chatThreadRepository.findById(threadId)
                .orElseThrow(() -> new IllegalArgumentException("Thread not found: " + threadId));

        // Verify user owns the thread
        if (!thread.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("Unauthorized access to thread");
        }

        // Save user message
        ChatMessage userMessage = ChatMessage.builder()
                .thread(thread)
                .role("user")
                .content(question)
                .build();
        chatMessageRepository.save(userMessage);

        // RAG: retrieve relevant chunks
        UUID articleId = thread.getArticle().getId();
        float[] questionEmbedding = embeddingService.getEmbedding(question);
        String embeddingStr = EmbeddingService.floatArrayToString(questionEmbedding);

        List<ArticleChunk> relevantChunks = articleChunkRepository.findSimilarChunks(
                articleId, embeddingStr, 5);

        // Build context
        String articleContext = relevantChunks.stream()
                .map(c -> "[Chunk " + c.getChunkIndex() + "] " + c.getText())
                .collect(Collectors.joining("\n\n"));

        // Get conversation history
        List<ChatMessage> history = chatMessageRepository.findByThreadIdOrderByCreatedAtAsc(threadId);
        String conversationHistory = history.stream()
                .map(m -> m.getRole().toUpperCase() + ": " + m.getContent())
                .collect(Collectors.joining("\n\n"));

        // Build prompt
        Article article = thread.getArticle();
        String systemPrompt = promptService.render("chat_rag.txt", Map.of(
                "article_title", article.getTitle(),
                "article_context", articleContext
        ));

        String userPrompt = "Conversation so far:\n" + conversationHistory +
                "\n\nNew question: " + question;

        // Call LLM
        String response = llmClient.complete(systemPrompt, userPrompt);

        // Build citations JSON
        String citationsJson = buildCitationsJson(relevantChunks);

        // Save assistant message
        ChatMessage assistantMessage = ChatMessage.builder()
                .thread(thread)
                .role("assistant")
                .content(response)
                .citationsJson(citationsJson)
                .build();
        assistantMessage = chatMessageRepository.save(assistantMessage);

        try {
            return new ChatMessageDTO(
                    assistantMessage.getId(),
                    assistantMessage.getRole(),
                    assistantMessage.getContent(),
                    objectMapper.readTree(citationsJson),
                    assistantMessage.getCreatedAt()
            );
        } catch (Exception e) {
            return new ChatMessageDTO(
                    assistantMessage.getId(),
                    assistantMessage.getRole(),
                    assistantMessage.getContent(),
                    null,
                    assistantMessage.getCreatedAt()
            );
        }
    }

    public List<ChatMessageDTO> getMessages(UUID threadId, UUID userId) {
        ChatThread thread = chatThreadRepository.findById(threadId)
                .orElseThrow(() -> new IllegalArgumentException("Thread not found: " + threadId));
        if (!thread.getUser().getId().equals(userId)) {
            throw new IllegalArgumentException("Unauthorized access to thread");
        }
        return chatMessageRepository.findByThreadIdOrderByCreatedAtAsc(threadId).stream()
                .map(m -> {
                    try {
                        return new ChatMessageDTO(
                                m.getId(),
                                m.getRole(),
                                m.getContent(),
                                m.getCitationsJson() != null ? objectMapper.readTree(m.getCitationsJson()) : null,
                                m.getCreatedAt()
                        );
                    } catch (Exception e) {
                        return new ChatMessageDTO(m.getId(), m.getRole(), m.getContent(), null, m.getCreatedAt());
                    }
                })
                .toList();
    }

    private String buildCitationsJson(List<ArticleChunk> chunks) {
        try {
            List<Map<String, Object>> citations = chunks.stream()
                    .map(c -> {
                        Map<String, Object> map = new HashMap<>();
                        map.put("chunk_id", c.getId().toString());
                        map.put("chunk_index", c.getChunkIndex());
                        map.put("text_preview", c.getText().substring(0, Math.min(100, c.getText().length())));
                        return map;
                    })
                    .toList();
            return objectMapper.writeValueAsString(citations);
        } catch (Exception e) {
            return "[]";
        }
    }
}
