package com.systemdesigndaily.controller;

import com.systemdesigndaily.dto.FlashcardDTO;
import com.systemdesigndaily.dto.FlashcardReviewRequest;
import com.systemdesigndaily.entity.User;
import com.systemdesigndaily.service.AuthService;
import com.systemdesigndaily.service.FlashcardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/flashcards")
@Tag(name = "Flashcards", description = "Spaced repetition flashcards")
public class FlashcardController {

    private final FlashcardService flashcardService;
    private final AuthService authService;

    public FlashcardController(FlashcardService flashcardService, AuthService authService) {
        this.flashcardService = flashcardService;
        this.authService = authService;
    }

    @GetMapping("/due")
    @Operation(summary = "Get flashcards due for review")
    public ResponseEntity<List<FlashcardDTO>> getDueFlashcards(
            @AuthenticationPrincipal UserDetails principal) {

        User user = authService.getCurrentUser(principal);
        List<FlashcardDTO> flashcards = flashcardService.getDueFlashcards(user.getId());
        return ResponseEntity.ok(flashcards);
    }

    @PostMapping("/{id}/review")
    @Operation(summary = "Review a flashcard with quality score (0-5)")
    public ResponseEntity<FlashcardDTO> reviewFlashcard(
            @PathVariable UUID id,
            @Valid @RequestBody FlashcardReviewRequest request) {

        FlashcardDTO flashcard = flashcardService.reviewFlashcard(id, request.quality());
        return ResponseEntity.ok(flashcard);
    }
}
