package com.musicapp.service;

import com.musicapp.dto.PlaylistDto;
import com.musicapp.dto.PlaylistRequest;
import com.musicapp.dto.TrackDto;
import com.musicapp.entity.*;
import com.musicapp.exception.ForbiddenException;
import com.musicapp.exception.ResourceNotFoundException;
import com.musicapp.repository.PlaylistRepository;
import com.musicapp.repository.PlaylistTrackRepository;
import com.musicapp.repository.TrackRepository;
import com.musicapp.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class PlaylistService {

    private final PlaylistRepository playlistRepository;
    private final PlaylistTrackRepository playlistTrackRepository;
    private final TrackRepository trackRepository;
    private final UserRepository userRepository;
    private final TrackService trackService;

    public PlaylistService(
            PlaylistRepository playlistRepository,
            PlaylistTrackRepository playlistTrackRepository,
            TrackRepository trackRepository,
            UserRepository userRepository,
            TrackService trackService
    ) {
        this.playlistRepository = playlistRepository;
        this.playlistTrackRepository = playlistTrackRepository;
        this.trackRepository = trackRepository;
        this.userRepository = userRepository;
        this.trackService = trackService;
    }

    @Transactional(readOnly = true)
    public List<PlaylistDto> getUserPlaylists(Long userId) {
        return playlistRepository.findAllByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(playlist -> toDto(playlist, userId))
                .toList();
    }

    @Transactional(readOnly = true)
    public PlaylistDto getPlaylist(Long playlistId, Long userId) {
        Playlist playlist = findOwnedPlaylist(playlistId, userId);
        return toDto(playlist, userId);
    }

    @Transactional
    public PlaylistDto createPlaylist(Long userId, PlaylistRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Playlist playlist = new Playlist();
        playlist.setUser(user);
        playlist.setName(request.name().trim());
        Playlist saved = playlistRepository.save(playlist);
        return PlaylistDto.from(saved, List.of());
    }

    @Transactional
    public PlaylistDto updatePlaylist(Long playlistId, Long userId, PlaylistRequest request) {
        Playlist playlist = findOwnedPlaylist(playlistId, userId);
        playlist.setName(request.name().trim());
        Playlist saved = playlistRepository.save(playlist);
        return toDto(saved, userId);
    }

    @Transactional
    public void deletePlaylist(Long playlistId, Long userId) {
        Playlist playlist = findOwnedPlaylist(playlistId, userId);
        playlistRepository.delete(playlist);
    }

    @Transactional
    public PlaylistDto addTrack(Long playlistId, Long trackId, Long userId) {
        Playlist playlist = findOwnedPlaylist(playlistId, userId);
        Track track = trackRepository.findById(trackId)
                .orElseThrow(() -> new ResourceNotFoundException("Track not found"));

        if (!playlistTrackRepository.existsByIdPlaylistIdAndIdTrackId(playlistId, trackId)) {
            int nextPosition = playlistTrackRepository.findMaxPositionByPlaylistId(playlistId) + 1;
            PlaylistTrack pt = new PlaylistTrack();
            pt.setId(new PlaylistTrackId(playlistId, trackId));
            pt.setPlaylist(playlist);
            pt.setTrack(track);
            pt.setPosition(nextPosition);
            playlistTrackRepository.save(pt);
        }

        return toDto(playlist, userId);
    }

    @Transactional
    public void removeTrack(Long playlistId, Long trackId, Long userId) {
        findOwnedPlaylist(playlistId, userId);
        if (!playlistTrackRepository.existsByIdPlaylistIdAndIdTrackId(playlistId, trackId)) {
            throw new ResourceNotFoundException("Track is not in this playlist");
        }
        playlistTrackRepository.deleteByIdPlaylistIdAndIdTrackId(playlistId, trackId);

        List<PlaylistTrack> remaining = playlistTrackRepository.findAllWithTrackByPlaylistId(playlistId);
        for (int i = 0; i < remaining.size(); i++) {
            remaining.get(i).setPosition(i);
        }
        playlistTrackRepository.saveAll(remaining);
    }

    private Playlist findOwnedPlaylist(Long playlistId, Long userId) {
        Playlist playlist = playlistRepository.findById(playlistId)
                .orElseThrow(() -> new ResourceNotFoundException("Playlist not found"));
        if (!playlist.getUser().getId().equals(userId)) {
            throw new ForbiddenException("You do not own this playlist");
        }
        return playlist;
    }

    private PlaylistDto toDto(Playlist playlist, Long userId) {
        List<Track> tracks = playlistTrackRepository.findAllWithTrackByPlaylistId(playlist.getId())
                .stream()
                .map(PlaylistTrack::getTrack)
                .toList();
        List<TrackDto> trackDtos = trackService.mapTracksWithLikes(tracks, userId);
        return PlaylistDto.from(playlist, trackDtos);
    }
}
