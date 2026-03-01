package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record ArticleDetailResponse(
        ArticleDTO article,
        JsonNode learningPack,
        ValidationReportDTO validationReport
) {}
