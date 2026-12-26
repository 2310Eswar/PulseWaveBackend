package com.musicapp.service;

import com.musicapp.client.SpotifyClient;
import com.musicapp.config.AppProperties;
import com.musicapp.dto.SpotifyStatusDto;
import com.musicapp.dto.SpotifyTokenDto;
import com.musicapp.dto.SpotifyTrackDto;
import com.musicapp.entity.SpotifyToken;
import com.musicapp.exception.BadRequestException;
import com.musicapp.exception.ExternalApiException;
import com.musicapp.repository.SpotifyTokenRepository;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.List;
import java.util.UUID;

@Service
public class SpotifyService {

    static final String SESSION_STATE_ATTR = "SPOTIFY_OAUTH_STATE";
    static final String SESSION_TOKEN_ID_ATTR = "SPOTIFY_TOKEN_ID";
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private final SpotifyClient spotifyClient;
    private final SpotifyTokenRepository spotifyTokenRepository;
    private final AppProperties appProperties;

    public SpotifyService(
            SpotifyClient spotifyClient,
            SpotifyTokenRepository spotifyTokenRepository,
            AppProperties appProperties
    ) {
        this.spotifyClient = spotifyClient;
        this.spotifyTokenRepository = spotifyTokenRepository;
        this.appProperties = appProperties;
    }

    public String initiateLogin(HttpSession session) {
        if (!spotifyClient.isConfigured()) {
            throw new BadRequestException("SPOTIFY_CLIENT_ID and SPOTIFY_CLIENT_SECRET must be configured on the backend");
        }
        byte[] randomBytes = new byte[24];
        SECURE_RANDOM.nextBytes(randomBytes);
        String state = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        session.setAttribute(SESSION_STATE_ATTR, state);
        return spotifyClient.buildAuthorizeUrl(state);
    }

    @Transactional
    public void handleCallback(String code, String state, HttpSession session) {
        Object expectedObj = session.getAttribute(SESSION_STATE_ATTR);
        session.removeAttribute(SESSION_STATE_ATTR);

        String expectedState = expectedObj instanceof String s ? s : null;
        if (!StringUtils.hasText(expectedState) || !StringUtils.hasText(state)
                || !MessageDigest.isEqual(
                        expectedState.getBytes(StandardCharsets.UTF_8),
                        state.getBytes(StandardCharsets.UTF_8))) {
            throw new BadRequestException("Invalid or expired Spotify OAuth state parameter");
        }
        if (!StringUtils.hasText(code)) {
            throw new BadRequestException("Missing authorization code from Spotify");
        }

        SpotifyClient.SpotifyTokenExchangeResponse tokenRes = spotifyClient.exchangeAuthorizationCode(code);
        SpotifyClient.SpotifyUserProfile profile = spotifyClient.getCurrentUserProfile(tokenRes.accessToken());

        String tokenId = getExistingTokenId(session);
        if (!StringUtils.hasText(tokenId)) {
            tokenId = UUID.randomUUID().toString();
            session.setAttribute(SESSION_TOKEN_ID_ATTR, tokenId);
        }

        SpotifyToken entity = spotifyTokenRepository.findById(tokenId).orElseGet(SpotifyToken::new);
        entity.setTokenId(tokenId);
        entity.setAccessToken(tokenRes.accessToken());
        if (StringUtils.hasText(tokenRes.refreshToken())) {
            entity.setRefreshToken(tokenRes.refreshToken());
        }
        long expiresIn = tokenRes.expiresIn() != null && tokenRes.expiresIn() > 0 ? tokenRes.expiresIn() : 3600L;
        entity.setExpiresAt(Instant.now().plusSeconds(expiresIn));
        if (profile != null) {
            entity.setDisplayName(profile.displayName());
            entity.setProduct(profile.product());
        }
        spotifyTokenRepository.save(entity);
    }

    @Transactional(readOnly = true)
    public SpotifyStatusDto getStatus(HttpSession session) {
        boolean configured = spotifyClient.isConfigured();
        String tokenId = getExistingTokenId(session);
        if (!StringUtils.hasText(tokenId)) {
            return new SpotifyStatusDto(configured, false, null, null);
        }
        return spotifyTokenRepository.findById(tokenId)
                .map(t -> new SpotifyStatusDto(configured, true, t.getDisplayName(), t.getProduct()))
                .orElseGet(() -> new SpotifyStatusDto(configured, false, null, null));
    }

    @Transactional
    public SpotifyTokenDto getValidAccessToken(HttpSession session) {
        SpotifyToken token = resolveValidToken(session);
        long remaining = Math.max(1L, Duration.between(Instant.now(), token.getExpiresAt()).getSeconds());
        return new SpotifyTokenDto(token.getAccessToken(), remaining);
    }

    @Transactional
    public List<SpotifyTrackDto> search(String query, HttpSession session) {
        if (!StringUtils.hasText(query)) {
            throw new BadRequestException("Search query 'q' must not be empty");
        }
        SpotifyToken token = resolveValidToken(session);
        try {
            return spotifyClient.searchTracks(token.getAccessToken(), query);
        } catch (ExternalApiException ex) {
            if (ex.getStatus() == HttpStatus.UNAUTHORIZED && StringUtils.hasText(token.getRefreshToken())) {
                SpotifyToken refreshed = forceRefresh(token, session);
                return spotifyClient.searchTracks(refreshed.getAccessToken(), query);
            }
            throw ex;
        }
    }

    @Transactional
    public void play(String deviceId, List<String> uris, HttpSession session) {
        SpotifyToken token = resolveValidToken(session);
        try {
            spotifyClient.startPlayback(token.getAccessToken(), deviceId, uris);
        } catch (ExternalApiException ex) {
            if (ex.getStatus() == HttpStatus.UNAUTHORIZED && StringUtils.hasText(token.getRefreshToken())) {
                SpotifyToken refreshed = forceRefresh(token, session);
                spotifyClient.startPlayback(refreshed.getAccessToken(), deviceId, uris);
                return;
            }
            throw ex;
        }
    }

    @Transactional
    public void logout(HttpSession session) {
        String tokenId = getExistingTokenId(session);
        if (StringUtils.hasText(tokenId)) {
            spotifyTokenRepository.deleteById(tokenId);
            session.removeAttribute(SESSION_TOKEN_ID_ATTR);
        }
        session.removeAttribute(SESSION_STATE_ATTR);
    }

    public String getFrontendRedirectUri() {
        return appProperties.getSpotify().getFrontendRedirectUri();
    }

    private SpotifyToken resolveValidToken(HttpSession session) {
        String tokenId = getExistingTokenId(session);
        if (!StringUtils.hasText(tokenId)) {
            throw new ExternalApiException(HttpStatus.UNAUTHORIZED, "Spotify is not connected. Please log in with Spotify.");
        }
        SpotifyToken token = spotifyTokenRepository.findById(tokenId)
                .orElseThrow(() -> new ExternalApiException(
                        HttpStatus.UNAUTHORIZED,
                        "Spotify session not found. Please log in with Spotify."
                ));

        if (token.getExpiresAt().minusSeconds(60).isBefore(Instant.now())) {
            return forceRefresh(token, session);
        }
        return token;
    }

    private SpotifyToken forceRefresh(SpotifyToken token, HttpSession session) {
        if (!StringUtils.hasText(token.getRefreshToken())) {
            clearToken(token.getTokenId(), session);
            throw new ExternalApiException(
                    HttpStatus.UNAUTHORIZED,
                    "Spotify token expired and no refresh token is available. Please reconnect."
            );
        }
        try {
            SpotifyClient.SpotifyTokenExchangeResponse refreshed =
                    spotifyClient.refreshAccessToken(token.getRefreshToken());
            token.setAccessToken(refreshed.accessToken());
            if (StringUtils.hasText(refreshed.refreshToken())) {
                token.setRefreshToken(refreshed.refreshToken());
            }
            long expiresIn = refreshed.expiresIn() != null && refreshed.expiresIn() > 0
                    ? refreshed.expiresIn()
                    : 3600L;
            token.setExpiresAt(Instant.now().plusSeconds(expiresIn));
            return spotifyTokenRepository.save(token);
        } catch (ExternalApiException ex) {
            if (ex.getStatus() == HttpStatus.UNAUTHORIZED) {
                clearToken(token.getTokenId(), session);
            }
            throw ex;
        }
    }

    private void clearToken(String tokenId, HttpSession session) {
        spotifyTokenRepository.deleteById(tokenId);
        if (session != null) {
            session.removeAttribute(SESSION_TOKEN_ID_ATTR);
        }
    }

    private String getExistingTokenId(HttpSession session) {
        if (session == null) {
            return null;
        }
        Object attr = session.getAttribute(SESSION_TOKEN_ID_ATTR);
        return attr instanceof String s ? s : null;
    }
}
