package com.musicapp.controller;

import com.musicapp.dto.TrackDto;
import com.musicapp.security.UserPrincipal;
import com.musicapp.service.LikeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/likes")
public class LikeController {

    private final LikeService likeService;

    public LikeController(LikeService likeService) {
        this.likeService = likeService;
    }

    @GetMapping
    public ResponseEntity<List<TrackDto>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(likeService.getLikedTracks(principal.getId()));
    }

    @PostMapping("/{trackId}")
    public ResponseEntity<TrackDto> like(
            @PathVariable Long trackId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(likeService.likeTrack(principal.getId(), trackId));
    }

    @DeleteMapping("/{trackId}")
    public ResponseEntity<Void> unlike(
            @PathVariable Long trackId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        likeService.unlikeTrack(principal.getId(), trackId);
        return ResponseEntity.noContent().build();
    }
}
