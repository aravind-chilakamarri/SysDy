package com.systemdesigndaily.dto;

import java.util.List;
import java.util.UUID;

public record TermDTO(
        UUID id,
        String term,
        String definitionShort,
        String definitionLong,
        String inArticleContext,
        List<String> examples,
        List<String> pitfalls,
        List<String> relatedTerms,
        List<String> canonicalRefs
) {}
