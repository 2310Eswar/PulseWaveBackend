package com.musicapp.controller;

import com.musicapp.client.AudiusClient;
import com.musicapp.client.ExternalTrackMetadata;
import com.musicapp.client.JamendoClient;
import com.musicapp.repository.TrackRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class TrackControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private TrackRepository trackRepository;

    @MockitoBean
    private AudiusClient audiusClient;

    @MockitoBean
    private JamendoClient jamendoClient;

    @BeforeEach
    void setUp() {
        trackRepository.deleteAll();
        when(audiusClient.getSourceName()).thenReturn(AudiusClient.SOURCE_NAME);
        when(jamendoClient.getSourceName()).thenReturn(JamendoClient.SOURCE_NAME);
    }

    @Test
    void trendingInterleavesSourcesAndUpsertsMetadataWithoutDuplicates() throws Exception {
        when(audiusClient.getTrending(anyInt())).thenReturn(List.of(
                new ExternalTrackMetadata("audius", "a1", "Audius Beat", "DJ Alpha", null, "Electronic",
                        180, "https://api.audius.co/v1/tracks/a1/stream", "https://img/a1.jpg",
                        "Audius Streaming", "https://audius.co/alpha/beat")
        ));
        when(jamendoClient.getTrending(anyInt())).thenReturn(List.of(
                new ExternalTrackMetadata("jamendo", "j1", "Jamendo Acoustic", "Indie Folk", "Woods", "Folk",
                        205, "https://mp3d.jamendo.com/j1.mp3", "https://img/j1.jpg",
                        "https://creativecommons.org/licenses/by/3.0/", "https://www.jamendo.com/track/j1")
        ));

        mockMvc.perform(get("/api/tracks/trending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].source").value("audius"))
                .andExpect(jsonPath("$[0].id").isNumber())
                .andExpect(jsonPath("$[0].sourcePageUrl").value("https://audius.co/alpha/beat"))
                .andExpect(jsonPath("$[1].source").value("jamendo"))
                .andExpect(jsonPath("$[1].license").value("https://creativecommons.org/licenses/by/3.0/"));

        mockMvc.perform(get("/api/tracks/trending"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2));

        assertThat(trackRepository.count()).isEqualTo(2);
    }

    @Test
    void searchValidatesQueryAndFiltersBySource() throws Exception {
        when(audiusClient.search(eq("synth"), anyInt())).thenReturn(List.of(
                new ExternalTrackMetadata("audius", "a2", "Synth Dusk", "Neon Pulse", null, "Synthwave",
                        240, "https://api.audius.co/v1/tracks/a2/stream", null,
                        "Audius Streaming", "https://audius.co/neon/synth-dusk")
        ));
        when(jamendoClient.search(eq("synth"), anyInt())).thenReturn(List.of());

        mockMvc.perform(get("/api/tracks/search").param("q", "synth").param("source", "audius"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].title").value("Synth Dusk"))
                .andExpect(jsonPath("$[0].artist").value("Neon Pulse"));

        mockMvc.perform(get("/api/tracks/search").param("q", "   "))
                .andExpect(status().isBadRequest());
    }
}
