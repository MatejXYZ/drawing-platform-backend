CREATE TABLE paintings (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    owner UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,
    published_at TIMESTAMPTZ,
    path TEXT,
    thumbnail BYTEA,

    CONSTRAINT fk_painting_owner
        FOREIGN KEY (owner) REFERENCES users (id)
);
