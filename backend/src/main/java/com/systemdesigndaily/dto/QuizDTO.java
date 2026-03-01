package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.UUID;

public record QuizDTO(
        UUID id,
        UUID articleId,
        JsonNode questions
) {}
