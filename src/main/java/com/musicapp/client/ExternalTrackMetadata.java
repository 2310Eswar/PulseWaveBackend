package com.musicapp.client;

public record ExternalTrackMetadata(
    String source,
    String sourceTrackId,
    String title,
    String artist,
    String album,
    String genre,
    Integer durationSec,
    String streamUrl,
    String coverUrl,
    String license,
    String sourcePageUrl
) {
}
