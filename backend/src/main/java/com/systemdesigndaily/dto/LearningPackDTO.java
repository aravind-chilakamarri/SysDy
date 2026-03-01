package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

public record LearningPackDTO(
        UUID articleId,
        String title,
        String sourceName,
        String canonicalUrl,
        LocalDateTime publishedAt,
        JsonNode pack,
        Double groundedScore,
        String validationStatus,
        List<String> warnings
) {}
