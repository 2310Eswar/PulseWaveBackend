package com.musicapp.client;

import com.musicapp.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class JamendoClientTest {

    @Test
    void skipsRemoteCallWhenClientIdMissing() {
        AppProperties props = new AppProperties();
        props.getMusic().getJamendo().setClientId("");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        JamendoClient client = new JamendoClient(builder, props);

        List<ExternalTrackMetadata> result = client.getTrending(10);

        server.verify();
        assertThat(result).isEmpty();
    }

    @Test
    void searchesJamendoAndMapsAttributionAndLicense() {
        AppProperties props = new AppProperties();
        props.getMusic().setTamilOnly(false);
        props.getMusic().getJamendo().setBaseUrl("https://api.jamendo.com/v3.0");
        props.getMusic().getJamendo().setClientId("jam-client-123");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        JamendoClient client = new JamendoClient(builder, props);

        String payload = """
                {
                  "results": [
                    {
                      "id": "1848357",
                      "name": "Midnight Horizon",
                      "duration": 198,
                      "artist_name": "Luna Echo",
                      "album_name": "Starlight",
                      "album_image": "https://img.jamendo.com/400.jpg",
                      "audio": "https://mp3d.jamendo.com/track/1848357.mp3",
                      "shareurl": "https://www.jamendo.com/track/1848357",
                      "license_ccurl": "https://creativecommons.org/licenses/by-nc/3.0/",
                      "musicinfo": {
                        "tags": {
                          "genres": ["ambient", "chillout"]
                        }
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.jamendo.com/v3.0/tracks/?client_id=jam-client-123&format=json&limit=5&search=midnight&audioformat=mp32&imagesize=400&include=musicinfo"))
                .andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        List<ExternalTrackMetadata> tracks = client.search("midnight", 5);

        server.verify();
        assertThat(tracks).hasSize(1);
        ExternalTrackMetadata t = tracks.get(0);
        assertThat(t.source()).isEqualTo("jamendo");
        assertThat(t.sourceTrackId()).isEqualTo("1848357");
        assertThat(t.title()).isEqualTo("Midnight Horizon");
        assertThat(t.artist()).isEqualTo("Luna Echo");
        assertThat(t.album()).isEqualTo("Starlight");
        assertThat(t.genre()).isEqualTo("ambient");
        assertThat(t.durationSec()).isEqualTo(198);
        assertThat(t.streamUrl()).isEqualTo("https://mp3d.jamendo.com/track/1848357.mp3");
        assertThat(t.license()).isEqualTo("https://creativecommons.org/licenses/by-nc/3.0/");
        assertThat(t.sourcePageUrl()).isEqualTo("https://www.jamendo.com/track/1848357");
    }
}
