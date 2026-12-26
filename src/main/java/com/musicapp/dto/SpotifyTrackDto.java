package com.musicapp.dto;

public record SpotifyTrackDto(
    String id,
    String uri,
    String name,
    String artist,
    String album,
    long durationMs,
    String coverUrl,
    String externalUrl
) {
}
