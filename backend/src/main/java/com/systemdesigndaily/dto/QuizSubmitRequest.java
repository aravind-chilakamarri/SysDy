package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;
import jakarta.validation.constraints.NotNull;

public record QuizSubmitRequest(
        @NotNull JsonNode answers
) {}
