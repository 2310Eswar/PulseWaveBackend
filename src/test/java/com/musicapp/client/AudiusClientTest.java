package com.musicapp.client;

import com.musicapp.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AudiusClientTest {

    @Test
    void fetchesTrendingAndMapsStreamAndSourcePageUrls() {
        AppProperties props = new AppProperties();
        props.getMusic().setTamilOnly(false);
        props.getMusic().getAudius().setBaseUrl("https://api.audius.co/v1");
        props.getMusic().getAudius().setAppName("PulseWave");
        props.getMusic().getAudius().setApiKey("test-audius-key");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AudiusClient client = new AudiusClient(builder, props);

        String payload = """
                {
                  "data": [
                    {
                      "id": "D7KyD",
                      "title": "Neon Skyline",
                      "duration": 214,
                      "genre": "Electronic",
                      "permalink": "/synthartist/neon-skyline",
                      "artwork": {
                        "150x150": "https://cdn.audius.co/150.jpg",
                        "480x480": "https://cdn.audius.co/480.jpg"
                      },
                      "user": {
                        "id": "u1",
                        "name": "Synth Artist",
                        "handle": "synthartist"
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.audius.co/v1/tracks/trending?app_name=PulseWave&limit=10"))
                .andExpect(header("Authorization", "Bearer test-audius-key"))
                .andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        List<ExternalTrackMetadata> tracks = client.getTrending(10);

        server.verify();
        assertThat(tracks).hasSize(1);
        ExternalTrackMetadata t = tracks.get(0);
        assertThat(t.source()).isEqualTo("audius");
        assertThat(t.sourceTrackId()).isEqualTo("D7KyD");
        assertThat(t.title()).isEqualTo("Neon Skyline");
        assertThat(t.artist()).isEqualTo("Synth Artist");
        assertThat(t.durationSec()).isEqualTo(214);
        assertThat(t.coverUrl()).isEqualTo("https://cdn.audius.co/480.jpg");
        assertThat(t.streamUrl()).isEqualTo("https://api.audius.co/v1/tracks/D7KyD/stream?app_name=PulseWave");
        assertThat(t.sourcePageUrl()).isEqualTo("https://audius.co/synthartist/neon-skyline");
    }

    @Test
    void returnsEmptyListWhenUpstreamFails() {
        AppProperties props = new AppProperties();
        props.getMusic().setTamilOnly(false);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AudiusClient client = new AudiusClient(builder, props);

        server.expect(requestTo("https://api.audius.co/v1/tracks/search?query=lofi&app_name=PulseWave&limit=5"))
                .andRespond(withServerError());

        List<ExternalTrackMetadata> tracks = client.search("lofi", 5);

        server.verify();
        assertThat(tracks).isEmpty();
    }

    @Test
    void filtersOutNonTamilFalsePositivesInTamilOnlyMode() {
        AppProperties props = new AppProperties();
        props.getMusic().setTamilOnly(true);
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        AudiusClient client = new AudiusClient(builder, props);

        String payload = """
                {
                  "data": [
                    {
                      "id": "t1",
                      "title": "Naan arindhean_Tamil",
                      "duration": 200,
                      "is_streamable": true,
                      "user": { "name": "Indie Tamil", "handle": "indietamil" }
                    },
                    {
                      "id": "t2",
                      "title": "Tail Lights",
                      "duration": 180,
                      "is_streamable": true,
                      "user": { "name": "Prod. Tamir Maor", "handle": "tamirmaor" }
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://api.audius.co/v1/tracks/search?query=tamil%20lofi&app_name=PulseWave&limit=25"))
                .andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        List<ExternalTrackMetadata> tracks = client.search("lofi", 5);

        server.verify();
        assertThat(tracks).hasSize(1);
        assertThat(tracks.get(0).sourceTrackId()).isEqualTo("t1");
    }
}
