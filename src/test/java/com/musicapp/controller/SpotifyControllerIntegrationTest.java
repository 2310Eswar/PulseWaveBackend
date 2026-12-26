package com.musicapp.controller;

import com.musicapp.client.SpotifyClient;
import com.musicapp.config.AppProperties;
import com.musicapp.dto.SpotifyTrackDto;
import com.musicapp.repository.SpotifyTokenRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SpotifyControllerIntegrationTest {

    @TestConfiguration
    static class StubSpotifyClientConfig {
        @Bean
        @Primary
        SpotifyClient stubSpotifyClient(AppProperties props) {
            props.getSpotify().setClientId("stub-client-id");
            props.getSpotify().setClientSecret("stub-client-secret");
            return new SpotifyClient(RestClient.builder(), props) {
                @Override
                public SpotifyTokenExchangeResponse exchangeAuthorizationCode(String code) {
                    return new SpotifyTokenExchangeResponse("access-1", "Bearer", 10L, "refresh-1", "streaming");
                }

                @Override
                public SpotifyTokenExchangeResponse refreshAccessToken(String refreshToken) {
                    return new SpotifyTokenExchangeResponse("access-refreshed", "Bearer", 3600L, "refresh-2", "streaming");
                }

                @Override
                public SpotifyUserProfile getCurrentUserProfile(String accessToken) {
                    return new SpotifyUserProfile("u1", "Tamil Listener", "listener@example.com", "premium");
                }

                @Override
                public List<SpotifyTrackDto> searchTracks(String accessToken, String query) {
                    return List.of(new SpotifyTrackDto(
                            "sp101",
                            "spotify:track:sp101",
                            "Why This Kolaveri Di",
                            "Dhanush",
                            "3",
                            240000L,
                            "https://i.scdn.co/image/3.jpg",
                            "https://open.spotify.com/track/sp101"
                    ));
                }
            };
        }
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private SpotifyTokenRepository spotifyTokenRepository;

    @BeforeEach
    void setUp() {
        spotifyTokenRepository.deleteAll();
    }

    @Test
    void oauthStateCheckTokenRefreshAndSearchKeepSecretsOnServer() throws Exception {
        // Login redirects to Spotify and stores state in session
        MvcResult loginResult = mockMvc.perform(get("/api/spotify/login"))
                .andExpect(status().isFound())
                .andReturn();

        MockHttpSession session = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertThat(session).isNotNull();
        String location = loginResult.getResponse().getHeader("Location");
        assertThat(location).contains("state=");
        String state = location.replaceAll(".*state=([^&]+).*", "$1");

        // Mismatched state is rejected
        mockMvc.perform(get("/callback")
                        .param("code", "auth-code")
                        .param("state", "wrong-state")
                        .session(session))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", org.hamcrest.Matchers.containsString("error=")));

        // Re-initiate login and complete callback with valid state
        MvcResult login2 = mockMvc.perform(get("/api/spotify/login")).andReturn();
        MockHttpSession session2 = (MockHttpSession) login2.getRequest().getSession(false);
        String state2 = login2.getResponse().getHeader("Location").replaceAll(".*state=([^&]+).*", "$1");

        mockMvc.perform(get("/callback")
                        .param("code", "auth-code")
                        .param("state", state2)
                        .session(session2))
                .andExpect(status().isFound())
                .andExpect(header().string("Location", "http://127.0.0.1:5173/spotify?connected=1"));

        // Status reports connected without leaking tokens or client secret
        mockMvc.perform(get("/api/spotify/status").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.connected").value(true))
                .andExpect(jsonPath("$.displayName").value("Tamil Listener"))
                .andExpect(jsonPath("$.product").value("premium"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.clientSecret").doesNotExist());

        // Token endpoint auto-refreshes (since expiresIn=10s < 60s threshold) and returns only accessToken
        mockMvc.perform(get("/api/spotify/token").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.accessToken").value("access-refreshed"))
                .andExpect(jsonPath("$.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.clientSecret").doesNotExist());

        // Search returns Spotify tracks
        mockMvc.perform(get("/api/spotify/search").param("q", "kolaveri").session(session2))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].name").value("Why This Kolaveri Di"))
                .andExpect(jsonPath("$[0].uri").value("spotify:track:sp101"));
    }
}
