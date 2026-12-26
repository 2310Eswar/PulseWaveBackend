package com.musicapp.service;

import com.musicapp.client.ExternalTrackMetadata;
import com.musicapp.client.MusicSourceClient;
import com.musicapp.dto.TrackDto;
import com.musicapp.entity.Track;
import com.musicapp.exception.BadRequestException;
import com.musicapp.repository.LikedTrackRepository;
import com.musicapp.repository.TrackRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.*;

@Service
public class TrackService {

    private static final int DEFAULT_LIMIT = 15;
    private static final int MAX_LIMIT = 30;

    private final List<MusicSourceClient> sourceClients;
    private final TrackRepository trackRepository;
    private final LikedTrackRepository likedTrackRepository;

    public TrackService(
            List<MusicSourceClient> sourceClients,
            TrackRepository trackRepository,
            LikedTrackRepository likedTrackRepository
    ) {
        this.sourceClients = sourceClients;
        this.trackRepository = trackRepository;
        this.likedTrackRepository = likedTrackRepository;
    }

    @Transactional
    public List<TrackDto> getTrending(Long currentUserId, String sourceFilter, int limit) {
        int clampedLimit = clampLimit(limit);
        List<MusicSourceClient> selectedClients = filterClients(sourceFilter);
        List<List<ExternalTrackMetadata>> perSource = selectedClients.stream()
                .map(client -> client.getTrending(clampedLimit))
                .toList();

        List<ExternalTrackMetadata> combined = interleave(perSource);
        return persistAndMap(combined, currentUserId);
    }

    @Transactional
    public List<TrackDto> search(String query, Long currentUserId, String sourceFilter, int limit) {
        if (!StringUtils.hasText(query)) {
            throw new BadRequestException("Search query 'q' must not be empty");
        }
        int clampedLimit = clampLimit(limit);
        List<MusicSourceClient> selectedClients = filterClients(sourceFilter);
        List<List<ExternalTrackMetadata>> perSource = selectedClients.stream()
                .map(client -> client.search(query.trim(), clampedLimit))
                .toList();

        List<ExternalTrackMetadata> combined = interleave(perSource);
        return persistAndMap(combined, currentUserId);
    }

    public List<TrackDto> mapTracksWithLikes(List<Track> tracks, Long currentUserId) {
        if (tracks.isEmpty()) {
            return List.of();
        }
        Set<Long> likedIds = resolveLikedTrackIds(currentUserId, tracks);
        return tracks.stream()
                .map(track -> TrackDto.from(track, likedIds.contains(track.getId())))
                .toList();
    }

    public Set<Long> resolveLikedTrackIds(Long currentUserId, Collection<Track> tracks) {
        if (currentUserId == null || tracks.isEmpty()) {
            return Set.of();
        }
        List<Long> trackIds = tracks.stream().map(Track::getId).toList();
        return likedTrackRepository.findLikedTrackIds(currentUserId, trackIds);
    }

    private List<TrackDto> persistAndMap(List<ExternalTrackMetadata> externalTracks, Long currentUserId) {
        if (externalTracks.isEmpty()) {
            return List.of();
        }
        List<Track> persisted = new ArrayList<>(externalTracks.size());
        Set<String> seenKeys = new HashSet<>();
        for (ExternalTrackMetadata meta : externalTracks) {
            String dedupKey = meta.source() + "::" + meta.sourceTrackId();
            if (!seenKeys.add(dedupKey)) {
                continue;
            }
            Track track = trackRepository.findBySourceAndSourceTrackId(meta.source(), meta.sourceTrackId())
                    .orElseGet(Track::new);
            track.setSource(truncate(meta.source(), 32));
            track.setSourceTrackId(truncate(meta.sourceTrackId(), 128));
            track.setTitle(truncate(meta.title(), 300));
            track.setArtist(truncate(meta.artist(), 255));
            track.setAlbum(truncate(meta.album(), 255));
            track.setGenre(truncate(meta.genre(), 120));
            track.setDurationSec(meta.durationSec() != null && meta.durationSec() >= 0 ? meta.durationSec() : 0);
            track.setStreamUrl(truncate(meta.streamUrl(), 1024));
            track.setCoverUrl(truncate(meta.coverUrl(), 1024));
            track.setLicense(truncate(meta.license(), 255));
            track.setSourcePageUrl(truncate(meta.sourcePageUrl(), 1024));
            persisted.add(trackRepository.save(track));
        }
        return mapTracksWithLikes(persisted, currentUserId);
    }

    private List<MusicSourceClient> filterClients(String sourceFilter) {
        if (!StringUtils.hasText(sourceFilter) || "all".equalsIgnoreCase(sourceFilter.trim())) {
            return sourceClients;
        }
        String normalized = sourceFilter.trim().toLowerCase(Locale.ROOT);
        List<MusicSourceClient> matched = sourceClients.stream()
                .filter(c -> c.getSourceName().equalsIgnoreCase(normalized))
                .toList();
        if (matched.isEmpty()) {
            throw new BadRequestException("Unsupported music source filter: " + sourceFilter);
        }
        return matched;
    }

    private List<ExternalTrackMetadata> interleave(List<List<ExternalTrackMetadata>> lists) {
        int max = lists.stream().mapToInt(List::size).max().orElse(0);
        List<ExternalTrackMetadata> result = new ArrayList<>();
        for (int i = 0; i < max; i++) {
            for (List<ExternalTrackMetadata> list : lists) {
                if (i < list.size()) {
                    result.add(list.get(i));
                }
            }
        }
        return result;
    }

    private int clampLimit(int limit) {
        if (limit <= 0) {
            return DEFAULT_LIMIT;
        }
        return Math.min(limit, MAX_LIMIT);
    }

    private String truncate(String value, int maxLen) {
        if (value == null) {
            return null;
        }
        return value.length() <= maxLen ? value : value.substring(0, maxLen);
    }
}
