package com.musicapp.controller;

import com.musicapp.dto.TrackDto;
import com.musicapp.security.UserPrincipal;
import com.musicapp.service.TrackService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/tracks")
public class TrackController {

    private final TrackService trackService;

    public TrackController(TrackService trackService) {
        this.trackService = trackService;
    }

    @GetMapping("/trending")
    public ResponseEntity<List<TrackDto>> trending(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam(defaultValue = "all") String source,
            @RequestParam(defaultValue = "15") int limit
    ) {
        Long userId = principal != null ? principal.getId() : null;
        return ResponseEntity.ok(trackService.getTrending(userId, source, limit));
    }

    @GetMapping("/search")
    public ResponseEntity<List<TrackDto>> search(
            @AuthenticationPrincipal UserPrincipal principal,
            @RequestParam("q") String query,
            @RequestParam(defaultValue = "all") String source,
            @RequestParam(defaultValue = "15") int limit
    ) {
        Long userId = principal != null ? principal.getId() : null;
        return ResponseEntity.ok(trackService.search(query, userId, source, limit));
    }
}
