package com.musicapp.controller;

import com.musicapp.client.YouTubeClient;
import com.musicapp.config.AppProperties;
import com.musicapp.dto.SongDto;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SongControllerIntegrationTest {

    @TestConfiguration
    static class StubYouTubeConfig {
        @Bean
        @Primary
        YouTubeClient stubYouTubeClient(AppProperties props) {
            return new YouTubeClient(RestClient.builder(), props) {
                @Override
                public List<SongDto> searchVideos(String query, int maxResults) {
                    return List.of(new SongDto(
                            "abc123",
                            "abc123",
                            "தமிழ் பாடல் & Hits",
                            "Tamil Music Channel",
                            "https://i.ytimg.com/vi/abc123/hqdefault.jpg",
                            "youtube",
                            "https://www.youtube.com/watch?v=abc123"
                    ));
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Test
    void searchReturnsParsedYouTubeResultsForTamilSongs() throws Exception {
        mockMvc.perform(get("/api/songs/search").param("q", "tamil songs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].videoId").value("abc123"))
                .andExpect(jsonPath("$[0].title").value("தமிழ் பாடல் & Hits"))
                .andExpect(jsonPath("$[0].channelTitle").value("Tamil Music Channel"))
                .andExpect(jsonPath("$[0].thumbnailUrl").value("https://i.ytimg.com/vi/abc123/hqdefault.jpg"));
    }
}
