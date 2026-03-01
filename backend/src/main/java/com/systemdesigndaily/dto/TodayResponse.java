package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

import java.util.List;

public record TodayResponse(
        ArticleDTO article,
        JsonNode learningPack,
        ValidationReportDTO validationReport,
        List<TermMentionDTO> terms
) {}
