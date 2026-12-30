-- Вход мобильного приложения. Сам токен не хранится, только его SHA-256: из копии базы войти нельзя.
CREATE TABLE access_tokens (
    token_hash varchar(64)              PRIMARY KEY,
    user_id    varchar(255)             NOT NULL REFERENCES users ON DELETE CASCADE,
    created_at timestamp with time zone NOT NULL,
    expires_at timestamp with time zone NOT NULL
);

CREATE INDEX access_tokens_user_id_idx ON access_tokens (user_id);
