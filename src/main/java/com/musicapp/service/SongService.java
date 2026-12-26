package com.musicapp.service;

import com.musicapp.client.YouTubeClient;
import com.musicapp.dto.SongDto;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.util.List;

@Service
public class SongService {

    private static final int DEFAULT_MAX_RESULTS = 20;

    private final YouTubeClient youTubeClient;

    public SongService(YouTubeClient youTubeClient) {
        this.youTubeClient = youTubeClient;
    }

    public List<SongDto> search(String query, int limit) {
        String effectiveQuery = StringUtils.hasText(query) ? query.trim() : "tamil songs";
        int clamped = limit > 0 ? limit : DEFAULT_MAX_RESULTS;
        return youTubeClient.searchVideos(effectiveQuery, clamped);
    }
}
