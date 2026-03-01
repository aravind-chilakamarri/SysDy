package com.systemdesigndaily.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

public record CreateThreadRequest(
        @NotNull UUID articleId
) {}
