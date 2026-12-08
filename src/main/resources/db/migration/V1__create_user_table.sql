CREATE TABLE users (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    username VARCHAR(100) NOT NULL,
    oidc_issuer VARCHAR(255) NOT NULL,
    oidc_subject VARCHAR(255) NOT NULL,
    role VARCHAR(20) NOT NULL DEFAULT 'USER',

    CONSTRAINT uq_user_username
        UNIQUE (username),

    CONSTRAINT uq_user_oidc_identity
        UNIQUE (oidc_issuer, oidc_subject),

    CONSTRAINT chk_user_role
        CHECK (role IN ('USER', 'ADMIN'))
);