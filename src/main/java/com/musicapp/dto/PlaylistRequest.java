package com.musicapp.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PlaylistRequest(
    @NotBlank(message = "Playlist name is required")
    @Size(min = 1, max = 150, message = "Playlist name must be between 1 and 150 characters")
    String name
) {
}
