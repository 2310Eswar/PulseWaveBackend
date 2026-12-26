package com.musicapp.service;

import com.musicapp.dto.TrackDto;
import com.musicapp.entity.LikedTrack;
import com.musicapp.entity.LikedTrackId;
import com.musicapp.entity.Track;
import com.musicapp.entity.User;
import com.musicapp.exception.ResourceNotFoundException;
import com.musicapp.repository.LikedTrackRepository;
import com.musicapp.repository.TrackRepository;
import com.musicapp.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LikeService {

    private final LikedTrackRepository likedTrackRepository;
    private final TrackRepository trackRepository;
    private final UserRepository userRepository;

    public LikeService(
            LikedTrackRepository likedTrackRepository,
            TrackRepository trackRepository,
            UserRepository userRepository
    ) {
        this.likedTrackRepository = likedTrackRepository;
        this.trackRepository = trackRepository;
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    public List<TrackDto> getLikedTracks(Long userId) {
        return likedTrackRepository.findAllWithTrackByUserId(userId).stream()
                .map(lt -> TrackDto.from(lt.getTrack(), true))
                .toList();
    }

    @Transactional
    public TrackDto likeTrack(Long userId, Long trackId) {
        Track track = trackRepository.findById(trackId)
                .orElseThrow(() -> new ResourceNotFoundException("Track not found"));

        if (!likedTrackRepository.existsByIdUserIdAndIdTrackId(userId, trackId)) {
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));
            LikedTrack likedTrack = new LikedTrack();
            likedTrack.setId(new LikedTrackId(userId, trackId));
            likedTrack.setUser(user);
            likedTrack.setTrack(track);
            likedTrackRepository.save(likedTrack);
        }

        return TrackDto.from(track, true);
    }

    @Transactional
    public void unlikeTrack(Long userId, Long trackId) {
        if (!trackRepository.existsById(trackId)) {
            throw new ResourceNotFoundException("Track not found");
        }
        likedTrackRepository.deleteByIdUserIdAndIdTrackId(userId, trackId);
    }
}
