package com.musicapp.controller;

import com.musicapp.dto.SpotifyPlayRequest;
import com.musicapp.dto.SpotifyStatusDto;
import com.musicapp.dto.SpotifyTokenDto;
import com.musicapp.dto.SpotifyTrackDto;
import com.musicapp.service.SpotifyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/spotify")
public class SpotifyController {

    private final SpotifyService spotifyService;

    public SpotifyController(SpotifyService spotifyService) {
        this.spotifyService = spotifyService;
    }

    @GetMapping("/login")
    public ResponseEntity<Void> login(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        String authorizeUrl = spotifyService.initiateLogin(session);
        return ResponseEntity.status(HttpStatus.FOUND)
                .header(HttpHeaders.LOCATION, authorizeUrl)
                .build();
    }

    @GetMapping("/status")
    public ResponseEntity<SpotifyStatusDto> status(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return ResponseEntity.ok(spotifyService.getStatus(session));
    }

    @GetMapping("/token")
    public ResponseEntity<SpotifyTokenDto> token(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        return ResponseEntity.ok(spotifyService.getValidAccessToken(session));
    }

    @GetMapping("/search")
    public ResponseEntity<List<SpotifyTrackDto>> search(
            @RequestParam("q") String query,
            HttpServletRequest request
    ) {
        HttpSession session = request.getSession(false);
        return ResponseEntity.ok(spotifyService.search(query, session));
    }

    @PutMapping("/play")
    public ResponseEntity<Void> play(
            @Valid @RequestBody SpotifyPlayRequest body,
            HttpServletRequest request
    ) {
        HttpSession session = request.getSession(false);
        spotifyService.play(body.deviceId(), body.uris(), session);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            spotifyService.logout(session);
        }
        return ResponseEntity.noContent().build();
    }
}
