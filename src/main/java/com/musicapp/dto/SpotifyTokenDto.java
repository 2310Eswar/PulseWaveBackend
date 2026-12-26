package com.musicapp.dto;

public record SpotifyTokenDto(
    String accessToken,
    long expiresInSec
) {
}
