package com.musicapp.dto;

import com.musicapp.entity.Playlist;

import java.time.Instant;
import java.util.List;

public record PlaylistDto(
    Long id,
    String name,
    Instant createdAt,
    int trackCount,
    List<TrackDto> tracks
) {
    public static PlaylistDto from(Playlist playlist, List<TrackDto> tracks) {
        return new PlaylistDto(
                playlist.getId(),
                playlist.getName(),
                playlist.getCreatedAt(),
                tracks.size(),
                tracks
        );
    }
}
