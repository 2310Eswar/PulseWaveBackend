.
package com.musicapp.client;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.musicapp.config.AppProperties;
import com.musicapp.dto.SpotifyTrackDto;
import com.musicapp.exception.ExternalApiException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.StringUtils;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Client for Spotify Accounts OAuth2 and Web API v1 (Personal tier compliant).
 * Never logs SPOTIFY_CLIENT_ID, SPOTIFY_CLIENT_SECRET, or user tokens.
 */
@Component
public class SpotifyClient {

    private static final Logger log = LoggerFactory.getLogger(SpotifyClient.class);

    private final RestClient restClient;
    private final AppProperties.Spotify config;

    public SpotifyClient(RestClient.Builder musicRestClientBuilder, AppProperties appProperties) {
        this.config = appProperties.getSpotify();
        this.restClient = musicRestClientBuilder.build();
    }

    @PostConstruct
    void logCredentialPresence() {
        log.info(
                "Spotify config status -> SPOTIFY_CLIENT_ID: {}, SPOTIFY_CLIENT_SECRET: {}",
                StringUtils.hasText(config.getClientId()) ? "present" : "missing",
                StringUtils.hasText(config.getClientSecret()) ? "present" : "missing"
        );
    }

    public boolean isConfigured() {
        return StringUtils.hasText(config.getClientId()) && StringUtils.hasText(config.getClientSecret());
    }

    public String buildAuthorizeUrl(String state) {
        return UriComponentsBuilder.fromUriString(trimTrailingSlash(config.getAccountsBaseUrl()) + "/authorize")
                .queryParam("client_id", config.getClientId().trim())
                .queryParam("response_type", "code")
                .queryParam("redirect_uri", config.getRedirectUri())
                .queryParam("scope", config.getScopes())
                .queryParam("state", state)
                .queryParam("show_dialog", "true")
                .build()
                .encode()
                .toUriString();
    }

    public SpotifyTokenExchangeResponse exchangeAuthorizationCode(String code) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "authorization_code");
        form.add("code", code);
        form.add("redirect_uri", config.getRedirectUri());
        return postTokenForm(form);
    }

    public SpotifyTokenExchangeResponse refreshAccessToken(String refreshToken) {
        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("grant_type", "refresh_token");
        form.add("refresh_token", refreshToken);
        return postTokenForm(form);
    }

    public SpotifyUserProfile getCurrentUserProfile(String accessToken) {
        URI uri = UriComponentsBuilder.fromUriString(trimTrailingSlash(config.getApiBaseUrl()) + "/me")
                .build()
                .toUri();
        try {
            return restClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(SpotifyUserProfile.class);
        } catch (HttpStatusCodeException ex) {
            throw mapSpotifyHttpError(ex);
        } catch (RestClientException ex) {
            throw new ExternalApiException(HttpStatus.BAD_GATEWAY, "Unable to reach Spotify profile API");
        }
    }

    public List<SpotifyTrackDto> searchTracks(String accessToken, String query) {
        URI uri = UriComponentsBuilder.fromUriString(trimTrailingSlash(config.getApiBaseUrl()) + "/search")
                .queryParam("q", query.trim())
                .queryParam("type", "track")
                .queryParam("market", "IN")
                .queryParam("limit", 10)
                .build()
                .encode()
                .toUri();

        try {
            SpotifySearchResponse response = restClient.get()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .retrieve()
                    .body(SpotifySearchResponse.class);
            if (response == null || response.tracks() == null || response.tracks().items() == null) {
                return List.of();
            }
            return response.tracks().items().stream()
                    .map(this::toTrackDto)
                    .filter(Objects::nonNull)
                    .toList();
        } catch (HttpStatusCodeException ex) {
            throw mapSpotifyHttpError(ex);
        } catch (RestClientException ex) {
            throw new ExternalApiException(HttpStatus.BAD_GATEWAY, "Unable to reach Spotify search API");
        }
    }

    public void startPlayback(String accessToken, String deviceId, List<String> uris) {
        URI uri = UriComponentsBuilder.fromUriString(trimTrailingSlash(config.getApiBaseUrl()) + "/me/player/play")
                .queryParam("device_id", deviceId)
                .build()
                .encode()
                .toUri();

        try {
            restClient.put()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(Map.of("uris", uris))
                    .retrieve()
                    .toBodilessEntity();
        } catch (HttpStatusCodeException ex) {
            throw mapSpotifyHttpError(ex);
        } catch (RestClientException ex) {
            throw new ExternalApiException(HttpStatus.BAD_GATEWAY, "Unable to reach Spotify playback API");
        }
    }

    private SpotifyTokenExchangeResponse postTokenForm(MultiValueMap<String, String> form) {
        URI uri = UriComponentsBuilder.fromUriString(trimTrailingSlash(config.getAccountsBaseUrl()) + "/api/token")
                .build()
                .toUri();
        String basicCredentials = config.getClientId().trim() + ":" + config.getClientSecret().trim();
        String encodedAuth = Base64.getEncoder().encodeToString(basicCredentials.getBytes(StandardCharsets.UTF_8));

        try {
            SpotifyTokenExchangeResponse response = restClient.post()
                    .uri(uri)
                    .header(HttpHeaders.AUTHORIZATION, "Basic " + encodedAuth)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(SpotifyTokenExchangeResponse.class);
            if (response == null || !StringUtils.hasText(response.accessToken())) {
                throw new ExternalApiException(HttpStatus.BAD_GATEWAY, "Spotify token endpoint returned an empty token");
            }
            return response;
        } catch (HttpStatusCodeException ex) {
            throw mapSpotifyHttpError(ex);
        } catch (RestClientException ex) {
            throw new ExternalApiException(HttpStatus.BAD_GATEWAY, "Unable to reach Spotify authentication service");
        }
    }

    private ExternalApiException mapSpotifyHttpError(HttpStatusCodeException ex) {
        int code = ex.getStatusCode().value();
        String body = ex.getResponseBodyAsString();
        String retryAfter = ex.getResponseHeaders() != null
                ? ex.getResponseHeaders().getFirst(HttpHeaders.RETRY_AFTER)
                : null;
        log.warn("Spotify API error HTTP {} (retryAfter={}): {}", code, retryAfter, body);

        if (code == 401) {
            return new ExternalApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Spotify session expired or unauthorized (401). Please reconnect your Spotify account."
            );
        }
        if (code == 403) {
            String detail = StringUtils.hasText(body) ? " Spotify response: " + body.replaceAll("\\s+", " ").trim() : "";
            return new ExternalApiException(
                    HttpStatus.FORBIDDEN,
                    "Spotify access forbidden (403). Under Spotify Personal tier, add your exact Spotify account email in Spotify Developer Dashboard -> Settings -> User Management and ensure the app owner has Spotify Premium." + detail
            );
        }
        if (code == 429) {
            if (body != null && body.contains("QUOTA_EXCEEDED")) {
                return new ExternalApiException(
                        HttpStatus.TOO_MANY_REQUESTS,
                        "Spotify Personal tier quota exceeded (429). Please wait for the quota window to reset before retrying.",
                        retryAfter
                );
            }
            String waitHint = StringUtils.hasText(retryAfter)
                    ? " Retry after " + retryAfter + " seconds."
                    : " Please wait before retrying.";
            return new ExternalApiException(
                    HttpStatus.TOO_MANY_REQUESTS,
                    "Spotify rate limit reached (429)." + waitHint,
                    retryAfter
            );
        }
        return new ExternalApiException(
                HttpStatus.BAD_GATEWAY,
                "Spotify API returned HTTP " + code
        );
    }

    private SpotifyTrackDto toTrackDto(SpotifyTrack item) {
        if (item == null || !StringUtils.hasText(item.id()) || !StringUtils.hasText(item.name())) {
            return null;
        }
        String artists = (item.artists() != null && !item.artists().isEmpty())
                ? item.artists().stream()
                        .map(SpotifyArtist::name)
                        .filter(StringUtils::hasText)
                        .collect(Collectors.joining(", "))
                : "Unknown Artist";
        String albumName = item.album() != null && StringUtils.hasText(item.album().name())
                ? item.album().name()
                : null;
        String coverUrl = pickCover(item.album());
        String externalUrl = item.externalUrls() != null && StringUtils.hasText(item.externalUrls().spotify())
                ? item.externalUrls().spotify()
                : "https://open.spotify.com/track/" + item.id();
        String uri = StringUtils.hasText(item.uri()) ? item.uri() : "spotify:track:" + item.id();
        long durationMs = item.durationMs() != null && item.durationMs() > 0 ? item.durationMs() : 0L;

        return new SpotifyTrackDto(
                item.id(),
                uri,
                item.name(),
                artists.isBlank() ? "Unknown Artist" : artists,
                albumName,
                durationMs,
                coverUrl,
                externalUrl
        );
    }

    private String pickCover(SpotifyAlbum album) {
        if (album == null || album.images() == null || album.images().isEmpty()) {
            return null;
        }
        return album.images().stream()
                .map(SpotifyImage::url)
                .filter(StringUtils::hasText)
                .findFirst()
                .orElse(null);
    }

    private String trimTrailingSlash(String url) {
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SpotifyTokenExchangeResponse(
            @JsonProperty("access_token") String accessToken,
            @JsonProperty("token_type") String tokenType,
            @JsonProperty("expires_in") Long expiresIn,
            @JsonProperty("refresh_token") String refreshToken,
            String scope
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record SpotifyUserProfile(
            String id,
            @JsonProperty("display_name") String displayName,
            String email,
            String product
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifySearchResponse(SpotifyTrackPage tracks) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifyTrackPage(List<SpotifyTrack> items) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifyTrack(
            String id,
            String uri,
            String name,
            @JsonProperty("duration_ms") Long durationMs,
            SpotifyAlbum album,
            List<SpotifyArtist> artists,
            @JsonProperty("external_urls") SpotifyExternalUrls externalUrls
    ) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifyAlbum(String name, List<SpotifyImage> images) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifyImage(String url, Integer width, Integer height) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifyArtist(String name) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record SpotifyExternalUrls(String spotify) {
    }
}
