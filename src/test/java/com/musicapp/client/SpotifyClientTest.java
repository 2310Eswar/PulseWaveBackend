package com.musicapp.client;

import com.musicapp.config.AppProperties;
import com.musicapp.dto.SpotifyTrackDto;
import com.musicapp.exception.ExternalApiException;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class SpotifyClientTest {

    private AppProperties createProps() {
        AppProperties props = new AppProperties();
        props.getSpotify().setClientId("client-123");
        props.getSpotify().setClientSecret("secret-456");
        props.getSpotify().setRedirectUri("http://127.0.0.1:8081/callback");
        return props;
    }

    @Test
    void buildsAuthorizeUrlWithExactScopesAndRedirectUri() {
        SpotifyClient client = new SpotifyClient(RestClient.builder(), createProps());
        String url = client.buildAuthorizeUrl("state-xyz");

        assertThat(url).startsWith("https://accounts.spotify.com/authorize?");
        assertThat(url).contains("client_id=client-123");
        assertThat(url).contains("response_type=code");
        assertThat(url).contains("redirect_uri=http://127.0.0.1:8081/callback");
        assertThat(url).contains("state=state-xyz");
        assertThat(url).contains("streaming%20user-read-email%20user-read-private%20user-modify-playback-state");
    }

    @Test
    void searchesTracksWithMarketInAndLimit10() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SpotifyClient client = new SpotifyClient(builder, createProps());

        String json = """
                {
                  "tracks": {
                    "items": [
                      {
                        "id": "sp1",
                        "uri": "spotify:track:sp1",
                        "name": "Munbe Vaa",
                        "duration_ms": 345000,
                        "album": {
                          "name": "Sillunu Oru Kaadhal",
                          "images": [
                            { "url": "https://i.scdn.co/image/cover1.jpg", "width": 640, "height": 640 }
                          ]
                        },
                        "artists": [
                          { "name": "A.R. Rahman" },
                          { "name": "Shreya Ghoshal" }
                        ],
                        "external_urls": {
                          "spotify": "https://open.spotify.com/track/sp1"
                        }
                      }
                    ]
                  }
                }
                """;

        server.expect(requestTo("https://api.spotify.com/v1/search?q=tamil&type=track&market=IN&limit=10"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer access-tok"))
                .andRespond(withSuccess(json, MediaType.APPLICATION_JSON));

        List<SpotifyTrackDto> results = client.searchTracks("access-tok", "tamil");

        server.verify();
        assertThat(results).hasSize(1);
        SpotifyTrackDto t = results.get(0);
        assertThat(t.id()).isEqualTo("sp1");
        assertThat(t.uri()).isEqualTo("spotify:track:sp1");
        assertThat(t.name()).isEqualTo("Munbe Vaa");
        assertThat(t.artist()).isEqualTo("A.R. Rahman, Shreya Ghoshal");
        assertThat(t.album()).isEqualTo("Sillunu Oru Kaadhal");
        assertThat(t.coverUrl()).isEqualTo("https://i.scdn.co/image/cover1.jpg");
        assertThat(t.externalUrl()).isEqualTo("https://open.spotify.com/track/sp1");
    }

    @Test
    void maps401And403And429WithClearMessages() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        SpotifyClient client = new SpotifyClient(builder, createProps());

        server.expect(requestTo("https://api.spotify.com/v1/search?q=a&type=track&market=IN&limit=10"))
                .andRespond(withUnauthorizedRequest());

        assertThatThrownBy(() -> client.searchTracks("tok", "a"))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(ex -> assertThat(((ExternalApiException) ex).getStatus()).isEqualTo(HttpStatus.UNAUTHORIZED));

        server.reset();
        server.expect(requestTo("https://api.spotify.com/v1/search?q=b&type=track&market=IN&limit=10"))
                .andRespond(withForbiddenRequest());

        assertThatThrownBy(() -> client.searchTracks("tok", "b"))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(ex -> {
                    ExternalApiException apiEx = (ExternalApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.FORBIDDEN);
                    assertThat(apiEx.getMessage()).contains("Personal tier");
                });

        server.reset();
        HttpHeaders rateHeaders = new HttpHeaders();
        rateHeaders.set(HttpHeaders.RETRY_AFTER, "12");
        server.expect(requestTo("https://api.spotify.com/v1/search?q=c&type=track&market=IN&limit=10"))
                .andRespond(withTooManyRequests().headers(rateHeaders).body("{\"error\":{\"reason\":\"QUOTA_EXCEEDED\"}}"));

        assertThatThrownBy(() -> client.searchTracks("tok", "c"))
                .isInstanceOf(ExternalApiException.class)
                .satisfies(ex -> {
                    ExternalApiException apiEx = (ExternalApiException) ex;
                    assertThat(apiEx.getStatus()).isEqualTo(HttpStatus.TOO_MANY_REQUESTS);
                    assertThat(apiEx.getRetryAfter()).isEqualTo("12");
                    assertThat(apiEx.getMessage()).contains("quota exceeded");
                });
    }
}
