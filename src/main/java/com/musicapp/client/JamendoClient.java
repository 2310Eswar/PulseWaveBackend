package com.musicapp.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.musicapp.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * Client for Jamendo API v3.0.
 * Requires JAMENDO_CLIENT_ID from environment; respects non-commercial / attribution / no-caching terms.
 */
@Component
public class JamendoClient implements MusicSourceClient {

    public static final String SOURCE_NAME = "jamendo";
    private static final Logger log = LoggerFactory.getLogger(JamendoClient.class);

    private final RestClient restClient;
    private final AppProperties.Music musicConfig;
    private final AppProperties.Music.Jamendo config;
    private volatile boolean missingClientIdLogged = false;

    public JamendoClient(RestClient.Builder musicRestClientBuilder, AppProperties appProperties) {
        this.musicConfig = appProperties.getMusic();
        this.config = musicConfig.getJamendo();
        this.restClient = musicRestClientBuilder.baseUrl(config.getBaseUrl()).build();
    }

    @Override
    public String getSourceName() {
        return SOURCE_NAME;
    }

    @Override
    public List<ExternalTrackMetadata> getTrending(int limit) {
        if (!hasClientId()) {
            return List.of();
        }
        boolean tamilOnly = musicConfig.isTamilOnly();
        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(normalizedBaseUrl() + "/tracks/")
                .queryParam("client_id", config.getClientId().trim())
                .queryParam("format", "json")
                .queryParam("limit", tamilOnly ? Math.max(limit * 2, 20) : limit)
                .queryParam("order", "popularity_total")
                .queryParam("audioformat", "mp32")
                .queryParam("imagesize", 400)
                .queryParam("include", "musicinfo");
        if (tamilOnly) {
            builder.queryParam("search", "tamil");
        }
        List<ExternalTrackMetadata> results = executeTrackQuery(builder.build().encode().toUri(), tamilOnly);
        return results.size() > limit ? results.subList(0, limit) : results;
    }

    @Override
    public List<ExternalTrackMetadata> search(String query, int limit) {
        if (!hasClientId() || !StringUtils.hasText(query)) {
            return List.of();
        }
        boolean tamilOnly = musicConfig.isTamilOnly();
        String effectiveQuery = tamilOnly ? TamilTrackFilter.buildTamilSearchQuery(query) : query.trim();

        URI uri = UriComponentsBuilder.fromUriString(normalizedBaseUrl() + "/tracks/")
                .queryParam("client_id", config.getClientId().trim())
                .queryParam("format", "json")
                .queryParam("limit", tamilOnly ? Math.max(limit * 2, 20) : limit)
                .queryParam("search", effectiveQuery)
                .queryParam("audioformat", "mp32")
                .queryParam("imagesize", 400)
                .queryParam("include", "musicinfo")
                .build()
                .encode()
                .toUri();
        List<ExternalTrackMetadata> results = executeTrackQuery(uri, tamilOnly);
        return results.size() > limit ? results.subList(0, limit) : results;
    }

    private String normalizedBaseUrl() {
        String baseUrl = config.getBaseUrl();
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private boolean hasClientId() {
        if (StringUtils.hasText(config.getClientId())) {
            return true;
        }
        if (!missingClientIdLogged) {
            log.warn("JAMENDO_CLIENT_ID is not set; Jamendo catalog queries are skipped");
            missingClientIdLogged = true;
        }
        return false;
    }

    private List<ExternalTrackMetadata> executeTrackQuery(URI uri, boolean requireTamil) {
        try {
            JamendoTracksResponse response = restClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(JamendoTracksResponse.class);
            if (response == null || response.results() == null) {
                return List.of();
            }
            return response.results().stream()
                    .filter(track -> !requireTamil || isTamilTrack(track))
                    .map(this::toMetadata)
                    .filter(Objects::nonNull)
                    .toList();
        } catch (RestClientException ex) {
            log.warn("Jamendo API request failed: {}", ex.getMessage());
            return Collections.emptyList();
        }
    }

    private boolean isTamilTrack(JamendoTrack track) {
        if (track == null) {
            return false;
        }
        String genres = (track.musicinfo() != null && track.musicinfo().tags() != null && track.musicinfo().tags().genres() != null)
                ? String.join(" ", track.musicinfo().tags().genres())
                : null;
        return TamilTrackFilter.isTamilTrack(
                track.name(),
                track.artistName(),
                track.albumName(),
                genres
        );
    }

    private ExternalTrackMetadata toMetadata(JamendoTrack track) {
        if (track == null
                || !StringUtils.hasText(track.id())
                || !StringUtils.hasText(track.name())
                || !StringUtils.hasText(track.audio())) {
            return null;
        }

        String artist = StringUtils.hasText(track.artistName()) ? track.artistName() : "Unknown Artist";
        String album = StringUtils.hasText(track.albumName()) ? track.albumName() : null;
        String coverUrl = StringUtils.hasText(track.albumImage())
                ? track.albumImage()
                : (StringUtils.hasText(track.image()) ? track.image() : null);
        String genre = extractGenre(track.musicinfo());
        String license = StringUtils.hasText(track.licenseCcurl())
                ? track.licenseCcurl()
                : "Creative Commons (Jamendo)";
        String sourcePageUrl = StringUtils.hasText(track.shareurl())
                ? track.shareurl()
                : "https://www.jamendo.com/track/" + track.id();
        int duration = track.duration() != null && track.duration() > 0 ? track.duration() : 0;

        return new ExternalTrackMetadata(
                SOURCE_NAME,
                track.id(),
                track.name(),
                artist,
                album,
                genre,
                duration,
                track.audio(),
                coverUrl,
                license,
                sourcePageUrl
        );
    }

    private String extractGenre(JamendoMusicInfo musicInfo) {
        if (musicInfo == null || musicInfo.tags() == null || musicInfo.tags().genres() == null) {
            return null;
        }
        return musicInfo.tags().genres().stream()
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record JamendoTracksResponse(List<JamendoTrack> results) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record JamendoTrack(
            String id,
            String name,
            Integer duration,
            @JsonProperty("artist_name") String artistName,
            @JsonProperty("album_name") String albumName,
            @JsonProperty("album_image") String albumImage,
            String image,
            String audio,
            String shareurl,
            @JsonProperty("license_ccurl") String licenseCcurl,
            JamendoMusicInfo musicinfo
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record JamendoMusicInfo(JamendoTags tags) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record JamendoTags(List<String> genres) {
    }
}
