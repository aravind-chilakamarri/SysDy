package com.systemdesigndaily.controller;

import com.systemdesigndaily.dto.ChatMessageDTO;
import com.systemdesigndaily.dto.ChatRequest;
import com.systemdesigndaily.dto.ChatThreadDTO;
import com.systemdesigndaily.dto.CreateThreadRequest;
import com.systemdesigndaily.entity.ChatThread;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.service.AuthService;
import com.systemdesigndaily.service.ChatService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/chat")
@Tag(name = "Chat", description = "RAG-powered article chat")
public class ChatController {

    private final ChatService chatService;
    private final AuthService authService;

    public ChatController(ChatService chatService, AuthService authService) {
        this.chatService = chatService;
        this.authService = authService;
    }

    @PostMapping("/threads")
    @Operation(summary = "Create a new chat thread for an article")
    public ResponseEntity<ChatThreadDTO> createThread(
            @AuthenticationPrincipal UserDetails principal,
            @Valid @RequestBody CreateThreadRequest request) {

        User user = authService.getCurrentUser(principal);
        ChatThread thread = chatService.createThread(user.getId(), request.articleId());
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(new ChatThreadDTO(thread.getId(), request.articleId(), thread.getCreatedAt()));
    }

    @GetMapping("/threads")
    @Operation(summary = "List chat threads, optionally filtered by article")
    public ResponseEntity<List<ChatThreadDTO>> getThreads(
            @AuthenticationPrincipal UserDetails principal,
            @RequestParam(required = false) UUID articleId) {

        User user = authService.getCurrentUser(principal);
        List<ChatThreadDTO> threads = chatService.getThreads(user.getId(), articleId);
        return ResponseEntity.ok(threads);
    }

    @PostMapping("/messages")
    @Operation(summary = "Send a message in a chat thread")
    public ResponseEntity<ChatMessageDTO> sendMessage(
            @AuthenticationPrincipal UserDetails principal,
            @Valid @RequestBody ChatRequest request) {

        User user = authService.getCurrentUser(principal);
        ChatMessageDTO message = chatService.sendMessage(request.threadId(), request.question(), user.getId());
        return ResponseEntity.ok(message);
    }

    @GetMapping("/threads/{id}/messages")
    @Operation(summary = "Get all messages in a chat thread")
    public ResponseEntity<List<ChatMessageDTO>> getMessages(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable UUID id) {
        User user = authService.getCurrentUser(principal);
        List<ChatMessageDTO> messages = chatService.getMessages(id, user.getId());
        return ResponseEntity.ok(messages);
    }
}
