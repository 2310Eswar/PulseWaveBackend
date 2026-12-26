package com.musicapp.dto;

import com.musicapp.entity.Track;

public record TrackDto(
    Long id,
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
    String sourcePageUrl,
    boolean liked
) {
    public static TrackDto from(Track track, boolean liked) {
        return new TrackDto(
                track.getId(),
                track.getSource(),
                track.getSourceTrackId(),
                track.getTitle(),
                track.getArtist(),
                track.getAlbum(),
                track.getGenre(),
                track.getDurationSec(),
                track.getStreamUrl(),
                track.getCoverUrl(),
                track.getLicense(),
                track.getSourcePageUrl(),
                liked
        );
    }
}
