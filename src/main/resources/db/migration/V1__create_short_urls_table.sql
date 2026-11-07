CREATE SEQUENCE short_urls_seq START WITH 1 INCREMENT BY 50;

CREATE TABLE short_urls (
    id           BIGINT PRIMARY KEY DEFAULT nextval('short_urls_seq'),
    short_key    VARCHAR(10) NOT NULL,
    original_url TEXT NOT NULL,
    created_at   TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    expires_at   TIMESTAMP WITH TIME ZONE,

    CONSTRAINT uq_short_key UNIQUE (short_key)
);

CREATE INDEX idx_short_urls_original_url ON short_urls (original_url);