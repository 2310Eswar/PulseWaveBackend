package com.musicapp.dto;

import jakarta.validation.constraints.NotNull;

public record PlayHistoryRequest(
    @NotNull(message = "trackId is required")
    Long trackId
) {
}
