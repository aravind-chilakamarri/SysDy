package com.systemdesigndaily.controller;

import com.systemdesigndaily.dto.QuizDTO;
import com.systemdesigndaily.dto.QuizResultDTO;
import com.systemdesigndaily.dto.QuizSubmitRequest;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.service.AuthService;
import com.systemdesigndaily.service.QuizService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@Tag(name = "Quiz", description = "Article quizzes")
public class QuizController {

    private final QuizService quizService;
    private final AuthService authService;

    public QuizController(QuizService quizService, AuthService authService) {
        this.quizService = quizService;
        this.authService = authService;
    }

    @GetMapping("/articles/{id}/quiz")
    @Operation(summary = "Get quiz for an article")
    public ResponseEntity<QuizDTO> getQuiz(@PathVariable UUID id) {
        QuizDTO quiz = quizService.getQuiz(id);
        return ResponseEntity.ok(quiz);
    }

    @PostMapping("/articles/{id}/quiz/submit")
    @Operation(summary = "Submit quiz answers")
    public ResponseEntity<QuizResultDTO> submitQuiz(
            @AuthenticationPrincipal UserDetails principal,
            @PathVariable UUID id,
            @Valid @RequestBody QuizSubmitRequest request) {

        User user = authService.getCurrentUser(principal);
        QuizResultDTO result = quizService.submitQuiz(user.getId(), id, request.answers());
        return ResponseEntity.ok(result);
    }
}
