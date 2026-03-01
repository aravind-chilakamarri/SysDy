package com.systemdesigndaily.dto;

import com.fasterxml.jackson.databind.JsonNode;

public record ValidationReportDTO(
        String status,
        Double scoreFaithfulness,
        Double scoreCoverage,
        Double scoreClarity,
        JsonNode issues
) {}
