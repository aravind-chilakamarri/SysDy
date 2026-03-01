package com.systemdesigndaily.controller;

import com.systemdesigndaily.dto.TermDTO;
import com.systemdesigndaily.dto.TermMentionDTO;
import com.systemdesigndaily.service.TermExplorerService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@Tag(name = "Terms", description = "Glossary term exploration")
public class TermController {

    private final TermExplorerService termExplorerService;

    public TermController(TermExplorerService termExplorerService) {
        this.termExplorerService = termExplorerService;
    }

    @GetMapping("/articles/{id}/terms")
    @Operation(summary = "Get term mentions in an article")
    public ResponseEntity<List<TermMentionDTO>> getArticleTerms(@PathVariable UUID id) {
        List<TermMentionDTO> terms = termExplorerService.detectTerms(id);
        return ResponseEntity.ok(terms);
    }

    @GetMapping("/terms/{termId}")
    @Operation(summary = "Get term card with optional article context")
    public ResponseEntity<TermDTO> getTermCard(
            @PathVariable UUID termId,
            @RequestParam(required = false) UUID articleId) {

        TermDTO term = termExplorerService.getTermCard(termId, articleId);
        return ResponseEntity.ok(term);
    }
}
