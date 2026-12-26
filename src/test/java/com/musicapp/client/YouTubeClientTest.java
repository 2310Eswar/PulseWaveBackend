package com.musicapp.client;

import com.musicapp.config.AppProperties;
import com.musicapp.dto.SongDto;
import com.musicapp.exception.BadRequestException;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class YouTubeClientTest {

    @Test
    void parsesVideoIdSnippetAndDecodesHtmlEntities() {
        AppProperties props = new AppProperties();
        props.getMusic().getYoutube().setBaseUrl("https://www.googleapis.com/youtube/v3");
        props.getMusic().getYoutube().setApiKey("test-yt-key");

        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        YouTubeClient client = new YouTubeClient(builder, props);

        String payload = """
                {
                  "items": [
                    {
                      "id": {
                        "kind": "youtube#video",
                        "videoId": "ytVid123"
                      },
                      "snippet": {
                        "title": "Kaavaalaa &amp; Hukum &#39;Tamil&#39; &quot;Hits&quot;",
                        "channelTitle": "Sun Music &amp; Indie",
                        "thumbnails": {
                          "default": { "url": "https://i.ytimg.com/vi/ytVid123/default.jpg" },
                          "medium": { "url": "https://i.ytimg.com/vi/ytVid123/mqdefault.jpg" },
                          "high": { "url": "https://i.ytimg.com/vi/ytVid123/hqdefault.jpg" }
                        }
                      }
                    }
                  ]
                }
                """;

        server.expect(requestTo("https://www.googleapis.com/youtube/v3/search?part=snippet&type=video&videoEmbeddable=true&maxResults=20&q=tamil%20songs&key=test-yt-key"))
                .andRespond(withSuccess(payload, MediaType.APPLICATION_JSON));

        List<SongDto> songs = client.searchVideos("tamil songs", 20);

        server.verify();
        assertThat(songs).hasSize(1);
        SongDto song = songs.get(0);
        assertThat(song.videoId()).isEqualTo("ytVid123");
        assertThat(song.title()).isEqualTo("Kaavaalaa & Hukum 'Tamil' \"Hits\"");
        assertThat(song.channelTitle()).isEqualTo("Sun Music & Indie");
        assertThat(song.thumbnailUrl()).isEqualTo("https://i.ytimg.com/vi/ytVid123/hqdefault.jpg");
        assertThat(song.source()).isEqualTo("youtube");
        assertThat(song.sourcePageUrl()).isEqualTo("https://www.youtube.com/watch?v=ytVid123");
    }

    @Test
    void throwsClearErrorWhenYouTubeKeyIsMissing() {
        AppProperties props = new AppProperties();
        props.getMusic().getYoutube().setApiKey("");

        YouTubeClient client = new YouTubeClient(RestClient.builder(), props);

        assertThatThrownBy(() -> client.searchVideos("tamil songs", 10))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("YOUTUBE_API_KEY is missing");
    }
}
