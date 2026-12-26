package com.musicapp.controller;

import com.musicapp.service.SpotifyService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
public class SpotifyCallbackController {

    private final SpotifyService spotifyService;

    public SpotifyCallbackController(SpotifyService spotifyService) {
        this.spotifyService = spotifyService;
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(
            @RequestParam(value = "code", required = false) String code,
            @RequestParam(value = "state", required = false) String state,
            @RequestParam(value = "error", required = false) String error,
            HttpServletRequest request
    ) {
        String baseRedirect = spotifyService.getFrontendRedirectUri();
        if (StringUtils.hasText(error)) {
            String target = UriComponentsBuilder.fromUriString(baseRedirect)
                    .queryParam("error", "Spotify login was denied: " + error)
                    .build()
                    .encode()
                    .toUriString();
            return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, target).build();
        }

        HttpSession session = request.getSession(false);
        if (session == null) {
            String target = UriComponentsBuilder.fromUriString(baseRedirect)
                    .queryParam("error", "Spotify OAuth session expired. Open the app via http://127.0.0.1:5173 and try again.")
                    .build()
                    .encode()
                    .toUriString();
            return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, target).build();
        }

        try {
            spotifyService.handleCallback(code, state, session);
            String target = UriComponentsBuilder.fromUriString(baseRedirect)
                    .queryParam("connected", "1")
                    .build()
                    .toUriString();
            return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, target).build();
        } catch (RuntimeException ex) {
            String target = UriComponentsBuilder.fromUriString(baseRedirect)
                    .queryParam("error", ex.getMessage())
                    .build()
                    .encode()
                    .toUriString();
            return ResponseEntity.status(HttpStatus.FOUND).header(HttpHeaders.LOCATION, target).build();
        }
    }
}
