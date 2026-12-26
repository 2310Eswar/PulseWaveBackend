package com.musicapp.dto;

public record SongDto(
    String id,
    String videoId,
    String title,
    String channelTitle,
    String thumbnailUrl,
    String source,
    String sourcePageUrl
) {
}
