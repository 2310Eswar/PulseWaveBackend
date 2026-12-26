package com.musicapp.controller;

import com.musicapp.dto.PlayHistoryDto;
import com.musicapp.dto.PlayHistoryRequest;
import com.musicapp.security.UserPrincipal;
import com.musicapp.service.HistoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/history")
public class HistoryController {

    private final HistoryService historyService;

    public HistoryController(HistoryService historyService) {
        this.historyService = historyService;
    }

    @GetMapping
    public ResponseEntity<List<PlayHistoryDto>> list(@AuthenticationPrincipal UserPrincipal principal) {
        return ResponseEntity.ok(historyService.getRecentHistory(principal.getId()));
    }

    @PostMapping
    public ResponseEntity<PlayHistoryDto> record(
            @Valid @RequestBody PlayHistoryRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(historyService.recordPlay(principal.getId(), request.trackId()));
    }
}
