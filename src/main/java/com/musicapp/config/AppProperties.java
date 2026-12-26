package com.musicapp.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * Strongly-typed application configuration properties mapped from environment-backed properties.
 */
@ConfigurationProperties(prefix = "app")
public class AppProperties {

    private final Jwt jwt = new Jwt();
    private final Cors cors = new Cors();
    private final Music music = new Music();
    private final Spotify spotify = new Spotify();

    public Jwt getJwt() {
        return jwt;
    }

    public Cors getCors() {
        return cors;
    }

    public Music getMusic() {
        return music;
    }

    public Spotify getSpotify() {
        return spotify;
    }

    public static class Jwt {
        private String secret;
        private long expirationMs = 86_400_000L;

        public String getSecret() {
            return secret;
        }

        public void setSecret(String secret) {
            this.secret = secret;
        }

        public long getExpirationMs() {
            return expirationMs;
        }

        public void setExpirationMs(long expirationMs) {
            this.expirationMs = expirationMs;
        }
    }

    public static class Cors {
        private List<String> allowedOrigins = List.of("http://localhost:5173");

        public List<String> getAllowedOrigins() {
            return allowedOrigins;
        }

        public void setAllowedOrigins(List<String> allowedOrigins) {
            this.allowedOrigins = allowedOrigins;
        }
    }

    public static class Music {
        private boolean tamilOnly = true;
        private String dir = "";
        private final Audius audius = new Audius();
        private final Jamendo jamendo = new Jamendo();
        private final YouTube youtube = new YouTube();

        public boolean isTamilOnly() {
            return tamilOnly;
        }

        public void setTamilOnly(boolean tamilOnly) {
            this.tamilOnly = tamilOnly;
        }

        public String getDir() {
            return dir;
        }

        public void setDir(String dir) {
            this.dir = dir;
        }

        public Audius getAudius() {
            return audius;
        }

        public Jamendo getJamendo() {
            return jamendo;
        }

        public YouTube getYoutube() {
            return youtube;
        }

        public static class YouTube {
            private String baseUrl = "https://www.googleapis.com/youtube/v3";
            private String apiKey = "";

            public String getBaseUrl() {
                return baseUrl;
            }

            public void setBaseUrl(String baseUrl) {
                this.baseUrl = baseUrl;
            }

            public String getApiKey() {
                return apiKey;
            }

            public void setApiKey(String apiKey) {
                this.apiKey = apiKey;
            }
        }

        public static class Audius {
            private String baseUrl = "https://api.audius.co/v1";
            private String apiKey = "";
            private String appName = "PulseWave";

            public String getBaseUrl() {
                return baseUrl;
            }

            public void setBaseUrl(String baseUrl) {
                this.baseUrl = baseUrl;
            }

            public String getApiKey() {
                return apiKey;
            }

            public void setApiKey(String apiKey) {
                this.apiKey = apiKey;
            }

            public String getAppName() {
                return appName;
            }

            public void setAppName(String appName) {
                this.appName = appName;
            }
        }

        public static class Jamendo {
            private String baseUrl = "https://api.jamendo.com/v3.0";
            private String clientId = "";

            public String getBaseUrl() {
                return baseUrl;
            }

            public void setBaseUrl(String baseUrl) {
                this.baseUrl = baseUrl;
            }

            public String getClientId() {
                return clientId;
            }

            public void setClientId(String clientId) {
                this.clientId = clientId;
            }
        }
    }

    public static class Spotify {
        private String clientId = "";
        private String clientSecret = "";
        private String redirectUri = "http://127.0.0.1:8081/callback";
        private String frontendRedirectUri = "http://127.0.0.1:5173/spotify";
        private String accountsBaseUrl = "https://accounts.spotify.com";
        private String apiBaseUrl = "https://api.spotify.com/v1";
        private String scopes = "streaming user-read-email user-read-private user-modify-playback-state";

        public String getClientId() {
            return clientId;
        }

        public void setClientId(String clientId) {
            this.clientId = clientId;
        }

        public String getClientSecret() {
            return clientSecret;
        }

        public void setClientSecret(String clientSecret) {
            this.clientSecret = clientSecret;
        }

        public String getRedirectUri() {
            return redirectUri;
        }

        public void setRedirectUri(String redirectUri) {
            this.redirectUri = redirectUri;
        }

        public String getFrontendRedirectUri() {
            return frontendRedirectUri;
        }

        public void setFrontendRedirectUri(String frontendRedirectUri) {
            this.frontendRedirectUri = frontendRedirectUri;
        }

        public String getAccountsBaseUrl() {
            return accountsBaseUrl;
        }

        public void setAccountsBaseUrl(String accountsBaseUrl) {
            this.accountsBaseUrl = accountsBaseUrl;
        }

        public String getApiBaseUrl() {
            return apiBaseUrl;
        }

        public void setApiBaseUrl(String apiBaseUrl) {
            this.apiBaseUrl = apiBaseUrl;
        }

        public String getScopes() {
            return scopes;
        }

        public void setScopes(String scopes) {
            this.scopes = scopes;
        }
    }
}
