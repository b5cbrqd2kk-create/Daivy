-- Схема базы данных Daivy (PostgreSQL). Выполняется при старте сервера.

CREATE TABLE IF NOT EXISTS users (
    id                 SERIAL PRIMARY KEY,
    login              VARCHAR(30)  NOT NULL UNIQUE,
    display_name       VARCHAR(60)  NOT NULL,
    password_hash      TEXT         NOT NULL,
    salt               TEXT         NOT NULL,
    role               VARCHAR(10)  NOT NULL DEFAULT 'USER' CHECK (role IN ('USER', 'ADMIN')),
    secret_question    TEXT         NOT NULL,
    secret_answer_hash TEXT         NOT NULL,
    is_blocked         BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at         BIGINT       NOT NULL
);

CREATE TABLE IF NOT EXISTS sessions (
    token      VARCHAR(64) PRIMARY KEY,
    user_id    INTEGER     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    created_at BIGINT      NOT NULL
);

CREATE TABLE IF NOT EXISTS genres (
    id   SERIAL PRIMARY KEY,
    name VARCHAR(40) NOT NULL UNIQUE
);

CREATE TABLE IF NOT EXISTS beats (
    id         SERIAL PRIMARY KEY,
    user_id    INTEGER     NOT NULL REFERENCES users (id) ON DELETE CASCADE,
    genre_id   INTEGER     REFERENCES genres (id) ON DELETE SET NULL,
    title      VARCHAR(60) NOT NULL,
    bpm        INTEGER     NOT NULL CHECK (bpm BETWEEN 40 AND 240),
    swing      INTEGER     NOT NULL CHECK (swing BETWEEN 0 AND 60),
    pattern    TEXT        NOT NULL,
    volumes    TEXT        NOT NULL,
    created_at BIGINT      NOT NULL,
    updated_at BIGINT      NOT NULL
);

CREATE INDEX IF NOT EXISTS idx_beats_user ON beats (user_id);

INSERT INTO genres (name) VALUES ('Трэп'), ('Дрилл'), ('Лоу-фай'), ('Хаус'), ('Бум-бэп')
ON CONFLICT (name) DO NOTHING;
