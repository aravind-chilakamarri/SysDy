package com.systemdesigndaily.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record TwoFactorSetupResponse(
        String secret,
        @JsonProperty("qr_code_url") String qrCodeUrl
) {}
