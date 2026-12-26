package com.musicapp.service;

import com.musicapp.dto.PlayHistoryDto;
import com.musicapp.dto.TrackDto;
import com.musicapp.entity.PlayHistory;
import com.musicapp.entity.Track;
import com.musicapp.entity.User;
import com.musicapp.exception.ResourceNotFoundException;
import com.musicapp.repository.PlayHistoryRepository;
import com.musicapp.repository.TrackRepository;
import com.musicapp.repository.UserRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;

@Service
public class HistoryService {

    private static final int DEFAULT_HISTORY_LIMIT = 50;

    private final PlayHistoryRepository playHistoryRepository;
    private final TrackRepository trackRepository;
    private final UserRepository userRepository;
    private final TrackService trackService;

    public HistoryService(
            PlayHistoryRepository playHistoryRepository,
            TrackRepository trackRepository,
            UserRepository userRepository,
            TrackService trackService
    ) {
        this.playHistoryRepository = playHistoryRepository;
        this.trackRepository = trackRepository;
        this.userRepository = userRepository;
        this.trackService = trackService;
    }

    @Transactional(readOnly = true)
    public List<PlayHistoryDto> getRecentHistory(Long userId) {
        List<PlayHistory> entries = playHistoryRepository.findRecentWithTrackByUserId(
                userId, PageRequest.of(0, DEFAULT_HISTORY_LIMIT)
        );
        List<Track> tracks = entries.stream().map(PlayHistory::getTrack).toList();
        Set<Long> likedIds = trackService.resolveLikedTrackIds(userId, tracks);

        return entries.stream()
                .map(entry -> new PlayHistoryDto(
                        entry.getId(),
                        entry.getPlayedAt(),
                        TrackDto.from(entry.getTrack(), likedIds.contains(entry.getTrack().getId()))
                ))
                .toList();
    }

    @Transactional
    public PlayHistoryDto recordPlay(Long userId, Long trackId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Track track = trackRepository.findById(trackId)
                .orElseThrow(() -> new ResourceNotFoundException("Track not found"));

        PlayHistory entry = new PlayHistory();
        entry.setUser(user);
        entry.setTrack(track);
        PlayHistory saved = playHistoryRepository.save(entry);

        boolean liked = !trackService.resolveLikedTrackIds(userId, List.of(track)).isEmpty();
        return new PlayHistoryDto(saved.getId(), saved.getPlayedAt(), TrackDto.from(track, liked));
    }
}
