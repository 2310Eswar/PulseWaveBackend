package com.musicapp.dto;

public record SpotifyStatusDto(
    boolean configured,
    boolean connected,
    String displayName,
    String product
) {
}
