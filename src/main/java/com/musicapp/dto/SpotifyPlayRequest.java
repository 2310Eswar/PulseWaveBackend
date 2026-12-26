package com.musicapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;

import java.util.List;

public record SpotifyPlayRequest(
    @NotBlank(message = "deviceId is required")
    String deviceId,

    @NotEmpty(message = "uris must not be empty")
    List<String> uris
) {
}
