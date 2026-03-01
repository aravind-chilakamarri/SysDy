package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record QuizResultDTO(
        double score,
        int total,
        JsonNode details
) {}
