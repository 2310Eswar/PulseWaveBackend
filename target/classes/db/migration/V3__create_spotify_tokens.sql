CREATE TABLE spotify_tokens (
    token_id VARCHAR(128) PRIMARY KEY,
    access_token VARCHAR(2048) NOT NULL,
    refresh_token VARCHAR(2048),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    display_name VARCHAR(255),
    product VARCHAR(64),
    updated_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT CURRENT_TIMESTAMP
);
