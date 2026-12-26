package com.musicapp.controller;

import com.musicapp.dto.PlayHistoryRequest;
import com.musicapp.dto.PlaylistRequest;
import com.musicapp.dto.RegisterRequest;
import com.musicapp.entity.Track;
import com.musicapp.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class LibraryControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PlayHistoryRepository playHistoryRepository;

    @Autowired
    private LikedTrackRepository likedTrackRepository;

    @Autowired
    private PlaylistTrackRepository playlistTrackRepository;

    @Autowired
    private PlaylistRepository playlistRepository;

    @Autowired
    private TrackRepository trackRepository;

    @Autowired
    private UserRepository userRepository;

    private Track sampleTrack;

    @BeforeEach
    void setUp() {
        playHistoryRepository.deleteAll();
        likedTrackRepository.deleteAll();
        playlistTrackRepository.deleteAll();
        playlistRepository.deleteAll();
        trackRepository.deleteAll();
        userRepository.deleteAll();

        Track t = new Track();
        t.setSource("jamendo");
        t.setSourceTrackId("999001");
        t.setTitle("Midnight Drift");
        t.setArtist("Orbit");
        t.setAlbum("Night Sky");
        t.setGenre("Ambient");
        t.setDurationSec(215);
        t.setStreamUrl("https://mp3d.jamendo.com/999001.mp3");
        t.setCoverUrl("https://img.jamendo.com/999001.jpg");
        t.setLicense("https://creativecommons.org/licenses/by/3.0/");
        t.setSourcePageUrl("https://www.jamendo.com/track/999001");
        sampleTrack = trackRepository.save(t);
    }

    private String registerAndGetToken(String name, String email) throws Exception {
        RegisterRequest req = new RegisterRequest(name, email, "StrongPass123!");
        MvcResult result = mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        JsonNode json = objectMapper.readTree(result.getResponse().getContentAsString());
        return json.get("token").asString();
    }

    @Test
    void playlistCrudEnforcesOwnershipAndManagesTracks() throws Exception {
        String ownerToken = registerAndGetToken("Owner User", "owner@example.com");
        String otherToken = registerAndGetToken("Other User", "other@example.com");

        MvcResult created = mockMvc.perform(post("/api/playlists")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlaylistRequest("Late Night Focus"))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Late Night Focus"))
                .andReturn();

        long playlistId = objectMapper.readTree(created.getResponse().getContentAsString()).get("id").asLong();

        // Non-owner cannot rename, add tracks, or delete
        mockMvc.perform(put("/api/playlists/" + playlistId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlaylistRequest("Hijacked"))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/playlists/" + playlistId + "/tracks/" + sampleTrack.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/playlists/" + playlistId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Owner adds track, renames, removes track, deletes
        mockMvc.perform(post("/api/playlists/" + playlistId + "/tracks/" + sampleTrack.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.trackCount").value(1))
                .andExpect(jsonPath("$.tracks[0].title").value("Midnight Drift"));

        mockMvc.perform(put("/api/playlists/" + playlistId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlaylistRequest("Deep Focus"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Deep Focus"));

        mockMvc.perform(delete("/api/playlists/" + playlistId + "/tracks/" + sampleTrack.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isNoContent());

        mockMvc.perform(delete("/api/playlists/" + playlistId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + ownerToken))
                .andExpect(status().isNoContent());
    }

    @Test
    void likesAndPlayHistoryWorkForAuthenticatedUser() throws Exception {
        String token = registerAndGetToken("Listener", "listener@example.com");

        mockMvc.perform(post("/api/likes/" + sampleTrack.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.liked").value(true));

        mockMvc.perform(get("/api/likes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id").value(sampleTrack.getId()));

        mockMvc.perform(post("/api/history")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new PlayHistoryRequest(sampleTrack.getId()))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.track.liked").value(true));

        mockMvc.perform(get("/api/history")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].track.title").value("Midnight Drift"));

        mockMvc.perform(delete("/api/likes/" + sampleTrack.getId())
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/likes")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));
    }
}
