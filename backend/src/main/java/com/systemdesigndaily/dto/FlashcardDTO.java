package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;
import java.util.UUID;

public record FlashcardDTO(
        UUID id,
        JsonNode card,
        Double ease,
        Integer intervalDays,
        LocalDateTime dueAt
) {}
