package com.systemdesigndaily.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TwoFactorStatusResponse(
        @JsonProperty("enabled") boolean enabled
) {}
