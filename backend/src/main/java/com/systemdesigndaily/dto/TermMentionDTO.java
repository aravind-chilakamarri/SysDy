package com.systemdesigndaily.dto;

import java.util.UUID;

public record TermMentionDTO(
        UUID termId,
        String term,
        Integer startOffset,
        Integer endOffset
) {}
