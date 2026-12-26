package com.musicapp.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.musicapp.config.AppProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Client for Audius REST API v1.
 * Fetches track metadata only; playback streams directly from Audius content nodes.
 */
@Component
public class AudiusClient implements MusicSourceClient {

    public static final String SOURCE_NAME = "audius";
    private static final Logger log = LoggerFactory.getLogger(AudiusClient.class);
    private static final List<String> TAMIL_TRENDING_QUERIES = List.of("tamil", "kollywood", "tamil lofi");

    private final RestClient restClient;
    private final AppProperties.Music musicConfig;
    private final AppProperties.Music.Audius config;

    public AudiusClient(RestClient.Builder musicRestClientBuilder, AppProperties appProperties) {
        this.musicConfig = appProperties.getMusic();
        this.config = musicConfig.getAudius();
        this.restClient = musicRestClientBuilder.baseUrl(config.getBaseUrl()).build();
    }

    @Override
    public String getSourceName() {
        return SOURCE_NAME;
    }

    @Override
    public List<ExternalTrackMetadata> getTrending(int limit) {
        if (musicConfig.isTamilOnly()) {
            return getTamilTrending(limit);
        }
        URI uri = UriComponentsBuilder.fromUriString(normalizedBaseUrl() + "/tracks/trending")
                .queryParam("app_name", config.getAppName())
                .queryParam("limit", limit)
                .build()
                .encode()
                .toUri();
        return executeTrackQuery(uri, false);
    }

    @Override
    public List<ExternalTrackMetadata> search(String query, int limit) {
        if (!StringUtils.hasText(query)) {
            return List.of();
        }
        boolean tamilOnly = musicConfig.isTamilOnly();
        String effectiveQuery = tamilOnly ? TamilTrackFilter.buildTamilSearchQuery(query) : query.trim();
        int fetchLimit = tamilOnly ? Math.max(limit * 2, 25) : limit;

        URI uri = UriComponentsBuilder.fromUriString(normalizedBaseUrl() + "/tracks/search")
                .queryParam("query", effectiveQuery)
                .queryParam("app_name", config.getAppName())
                .queryParam("limit", fetchLimit)
                .build()
                .encode()
                .toUri();

        List<ExternalTrackMetadata> results = executeTrackQuery(uri, tamilOnly);
        return results.size() > limit ? results.subList(0, limit) : results;
    }

    private List<ExternalTrackMetadata> getTamilTrending(int limit) {
        Map<String, ExternalTrackMetadata> deduped = new LinkedHashMap<>();
        int perQueryLimit = Math.max(limit, 20);
        for (String term : TAMIL_TRENDING_QUERIES) {
            URI uri = UriComponentsBuilder.fromUriString(normalizedBaseUrl() + "/tracks/search")
                    .queryParam("query", term)
                    .queryParam("app_name", config.getAppName())
                    .queryParam("limit", perQueryLimit)
                    .build()
                    .encode()
                    .toUri();
            for (ExternalTrackMetadata track : executeTrackQuery(uri, true)) {
                deduped.putIfAbsent(track.sourceTrackId(), track);
                if (deduped.size() >= limit) {
                    return new ArrayList<>(deduped.values());
                }
            }
        }
        return new ArrayList<>(deduped.values());
    }

    private String normalizedBaseUrl() {
        String baseUrl = config.getBaseUrl();
        return baseUrl.endsWith("/") ? baseUrl.substring(0, baseUrl.length() - 1) : baseUrl;
    }

    private List<ExternalTrackMetadata> executeTrackQuery(URI uri, boolean requireTamil) {
        try {
            RestClient.RequestHeadersSpec<?> spec = restClient.get().uri(uri);
            if (StringUtils.hasText(config.getApiKey())) {
                String bearerToken = config.getApiKey().trim();
                spec = spec.header(HttpHeaders.AUTHORIZATION, "Bearer " + bearerToken);
            }
            AudiusTrackListResponse response = spec.retrieve().body(AudiusTrackListResponse.class);
            if (response == null || response.data() == null) {
                return List.of();
            }
            return response.data().stream()
                    .filter(track -> !requireTamil || isTamilTrack(track))
                    .map(this::toMetadata)
                    .filter(Objects::nonNull)
                    .toList();
        } catch (RestClientException ex) {
            log.warn("Audius API request failed for {}: {}", uri, ex.getMessage());
            return Collections.emptyList();
        }
    }

    private boolean isTamilTrack(AudiusTrack track) {
        if (track == null) {
            return false;
        }
        String artistName = track.user() != null ? track.user().name() : null;
        String handle = track.user() != null ? track.user().handle() : null;
        return TamilTrackFilter.isTamilTrack(
                track.title(),
                track.tags(),
                track.description(),
                track.genre(),
                artistName,
                handle
        );
    }

    private ExternalTrackMetadata toMetadata(AudiusTrack track) {
        if (track == null || !StringUtils.hasText(track.id()) || !StringUtils.hasText(track.title())) {
            return null;
        }
        if (Boolean.FALSE.equals(track.isStreamable())) {
            return null;
        }
        if (Boolean.TRUE.equals(track.isStreamGated())
                && track.access() != null
                && Boolean.FALSE.equals(track.access().stream())) {
            return null;
        }

        String artistName = (track.user() != null && StringUtils.hasText(track.user().name()))
                ? track.user().name()
                : (track.user() != null && StringUtils.hasText(track.user().handle()))
                ? track.user().handle()
                : "Unknown Artist";

        String encodedAppName = URLEncoder.encode(config.getAppName(), StandardCharsets.UTF_8);
        String baseUrl = config.getBaseUrl().endsWith("/")
                ? config.getBaseUrl().substring(0, config.getBaseUrl().length() - 1)
                : config.getBaseUrl();
        String streamUrl = baseUrl + "/tracks/" + track.id() + "/stream?app_name=" + encodedAppName;

        String coverUrl = pickArtwork(track.artwork());
        String sourcePageUrl = resolveSourcePageUrl(track.id(), track.permalink());
        String license = StringUtils.hasText(track.license())
                ? track.license()
                : "Audius Streaming (Artist Rights)";

        int duration = track.duration() != null && track.duration() > 0 ? track.duration() : 0;

        return new ExternalTrackMetadata(
                SOURCE_NAME,
                track.id(),
                track.title(),
                artistName,
                null,
                StringUtils.hasText(track.genre()) ? track.genre() : null,
                duration,
                streamUrl,
                coverUrl,
                license,
                sourcePageUrl
        );
    }

    private String pickArtwork(AudiusArtwork artwork) {
        if (artwork == null) {
            return null;
        }
        if (StringUtils.hasText(artwork.medium())) {
            return artwork.medium();
        }
        if (StringUtils.hasText(artwork.large())) {
            return artwork.large();
        }
        return StringUtils.hasText(artwork.small()) ? artwork.small() : null;
    }

    private String resolveSourcePageUrl(String id, String permalink) {
        if (StringUtils.hasText(permalink)) {
            if (permalink.startsWith("http://") || permalink.startsWith("https://")) {
                return permalink;
            }
            return "https://audius.co" + (permalink.startsWith("/") ? permalink : "/" + permalink);
        }
        return "https://audius.co/tracks/" + id;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AudiusTrackListResponse(List<AudiusTrack> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AudiusTrack(
            String id,
            String title,
            Integer duration,
            String genre,
            String tags,
            String description,
            String permalink,
            String license,
            @JsonProperty("is_streamable") Boolean isStreamable,
            @JsonProperty("is_stream_gated") Boolean isStreamGated,
            AudiusAccess access,
            AudiusArtwork artwork,
            AudiusUser user
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AudiusArtwork(
            @JsonProperty("150x150") String small,
            @JsonProperty("480x480") String medium,
            @JsonProperty("1000x1000") String large
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AudiusAccess(Boolean stream) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record AudiusUser(
            String id,
            String name,
            String handle
    ) {
    }
}
