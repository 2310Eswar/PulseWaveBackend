package com.musicapp.dto;

import java.time.Instant;

public record PlayHistoryDto(
    Long id,
    Instant playedAt,
    TrackDto track
) {
}
