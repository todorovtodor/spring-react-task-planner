-- One account per e-mail (ignoring case) and per Google identity, also under concurrent requests.
CREATE UNIQUE INDEX uk_users_email ON users (lower(email));
CREATE UNIQUE INDEX uk_users_provider_id ON users (provider_id);

CREATE INDEX idx_task_user_id ON task (user_id);

-- Spring Security's own table for OAuth2 tokens (JdbcOAuth2AuthorizedClientService). The foreign key
-- moves the tokens along when a user is renamed and removes them with the user.
CREATE TABLE oauth2_authorized_client (
    client_registration_id  VARCHAR(100) NOT NULL,
    principal_name          VARCHAR(255) NOT NULL REFERENCES users (username) ON UPDATE CASCADE ON DELETE CASCADE,
    access_token_type       VARCHAR(100) NOT NULL,
    access_token_value      BYTEA        NOT NULL,
    access_token_issued_at  TIMESTAMP    NOT NULL,
    access_token_expires_at TIMESTAMP    NOT NULL,
    access_token_scopes     VARCHAR(1000),
    refresh_token_value     BYTEA,
    refresh_token_issued_at TIMESTAMP,
    created_at              TIMESTAMP DEFAULT CURRENT_TIMESTAMP NOT NULL,
    PRIMARY KEY (client_registration_id, principal_name)
);

ALTER TABLE users
    DROP COLUMN provider_access_token,
    DROP COLUMN provider_refresh_token,
    DROP COLUMN provider_token_expiry;
