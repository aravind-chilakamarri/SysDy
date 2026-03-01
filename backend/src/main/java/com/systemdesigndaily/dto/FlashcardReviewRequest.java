package com.systemdesigndaily.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

public record FlashcardReviewRequest(
        @Min(0) @Max(5) int quality
) {}
