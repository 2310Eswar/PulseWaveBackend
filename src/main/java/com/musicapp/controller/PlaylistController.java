package com.musicapp.controller;

import com.musicapp.dto.PlaylistDto;
import com.musicapp.dto.PlaylistRequest;
import com.musicapp.security.UserPrincipal;
import com.musicapp.service.PlaylistService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/playlists")
public class PlaylistController {

    private final PlaylistService playlistService;

    public PlaylistController(PlaylistService playlistService) {
        this.playlistService = playlistService;
    }

    @GetMapping
    public ResponseEntity<List<PlaylistDto>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(playlistService.getUserPlaylists(principal.getId()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<PlaylistDto> getOne(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(playlistService.getPlaylist(id, principal.getId()));
    }

    @PostMapping
    public ResponseEntity<PlaylistDto> create(
            @Valid @RequestBody PlaylistRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(playlistService.createPlaylist(principal.getId(), request));
    }

    @PutMapping("/{id}")
    public ResponseEntity<PlaylistDto> update(
            @PathVariable Long id,
            @Valid @RequestBody PlaylistRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(playlistService.updatePlaylist(id, principal.getId(), request));
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        playlistService.deletePlaylist(id, principal.getId());
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/tracks/{trackId}")
    public ResponseEntity<PlaylistDto> addTrack(
            @PathVariable Long id,
            @PathVariable Long trackId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.ok(playlistService.addTrack(id, trackId, principal.getId()));
    }

    @DeleteMapping("/{id}/tracks/{trackId}")
    public ResponseEntity<Void> removeTrack(
            @PathVariable Long id,
            @PathVariable Long trackId,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        playlistService.removeTrack(id, trackId, principal.getId());
        return ResponseEntity.noContent().build();
    }
}
