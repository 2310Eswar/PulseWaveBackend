package com.musicapp.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.musicapp.config.AppProperties;
import com.musicapp.dto.SongDto;
import com.musicapp.exception.BadRequestException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.HtmlUtils;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.Objects;

/**
 * Client for YouTube Data API v3 search (/youtube/v3/search).
 * Reads YOUTUBE_API_KEY from environment configuration without ever logging the key value.
 */
@Component
public class YouTubeClient {

    private static final Logger log = LoggerFactory.getLogger(YouTubeClient.class);

    private final RestClient restClient;
    private final AppProperties.Music.YouTube config;

    public YouTubeClient(RestClient.Builder musicRestClientBuilder, AppProperties appProperties) {
        this.config = appProperties.getMusic().getYoutube();
        this.restClient = musicRestClientBuilder.build();
    }

    @PostConstruct
    void logKeyPresence() {
        log.info("YOUTUBE_API_KEY configured: {}", StringUtils.hasText(config.getApiKey()) ? "present" : "missing");
    }

    public List<SongDto> searchVideos(String query, int maxResults) {
        if (!StringUtils.hasText(config.getApiKey())) {
            throw new BadRequestException("YOUTUBE_API_KEY is missing on the backend");
        }
        String effectiveQuery = StringUtils.hasText(query) ? query.trim() : "tamil songs";
        int clampedLimit = Math.max(1, Math.min(maxResults, 25));

        URI uri = UriComponentsBuilder.fromUriString(normalizedBaseUrl() + "/search")
                .queryParam("part", "snippet")
                .queryParam("type", "video")
                .queryParam("videoEmbeddable", "true")
                .queryParam("maxResults", clampedLimit)
                .queryParam("q", effectiveQuery)
                .queryParam("key", config.getApiKey().trim())
                .build()
                .encode()
                .toUri();

        try {
            YouTubeSearchResponse response = restClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(YouTubeSearchResponse.class);
            if (response == null || response.items() == null) {
                return List.of();
            }
            return response.items().stream()
                    .map(this::toSongDto)
                    .filter(Objects::nonNull)
                    .toList();
        } catch (HttpStatusCodeException ex) {
            log.warn("YouTube search failed with HTTP status {}", ex.getStatusCode().value());
            throw new BadRequestException("YouTube search failed with status " + ex.getStatusCode().value());
        } catch (RestClientException ex) {
            log.warn("YouTube search request failed ({})", ex.getClass().getSimpleName());
            throw new BadRequestException("Unable to reach YouTube search API");
        }
    }

    private SongDto toSongDto(YouTubeSearchItem item) {
        if (item == null || item.id() == null || !StringUtils.hasText(item.id().videoId()) || item.snippet() == null) {
            return null;
        }
        String videoId = item.id().videoId().trim();
        String rawTitle = StringUtils.hasText(item.snippet().title()) ? item.snippet().title() : "Untitled Video";
        String rawChannel = StringUtils.hasText(item.snippet().channelTitle()) ? item.snippet().channelTitle() : "YouTube";

        String title = HtmlUtils.htmlUnescape(rawTitle).trim();
        String channelTitle = HtmlUtils.htmlUnescape(rawChannel).trim();
        String thumbnailUrl = pickThumbnail(item.snippet().thumbnails());

        return new SongDto(
                videoId,
                videoId,
                title,
                channelTitle,
                thumbnailUrl,
                "youtube",
                "https://www.youtube.com/watch?v=" + videoId
        );
    }

    private String pickThumbnail(YouTubeThumbnails thumbnails) {
        if (thumbnails == null) {
            return null;
        }
        if (thumbnails.high() != null && StringUtils.hasText(thumbnails.high().url())) {
            return thumbnails.high().url();
        }
        if (thumbnails.medium() != null && StringUtils.hasText(thumbnails.medium().url())) {
            return thumbnails.medium().url();
        }
        if (thumbnails.defaultThumb() != null && StringUtils.hasText(thumbnails.defaultThumb().url())) {
            return thumbnails.defaultThumb().url();
        }
        return null;
    }

    private String normalizedBaseUrl() {
        String baseUrl = config.getBaseUrl();
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record YouTubeSearchResponse(List<YouTubeSearchItem> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record YouTubeSearchItem(
            YouTubeVideoId id,
            YouTubeSnippet snippet
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record YouTubeVideoId(
            String kind,
            String videoId
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record YouTubeSnippet(
            String title,
            String channelTitle,
            YouTubeThumbnails thumbnails
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record YouTubeThumbnails(
            @JsonProperty("default") YouTubeThumbnail defaultThumb,
            YouTubeThumbnail medium,
            YouTubeThumbnail high
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record YouTubeThumbnail(String url) {
    }
}
