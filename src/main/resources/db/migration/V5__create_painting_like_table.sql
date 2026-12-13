CREATE TABLE painting_like (
    user_id UUID NOT NULL,
    painting_id UUID NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP,

    CONSTRAINT pk_painting_like
        PRIMARY KEY (user_id, painting_id), -- prevents duplicate likes

    CONSTRAINT fk_painting_like_user
        FOREIGN KEY (user_id) REFERENCES users (id),

    CONSTRAINT fk_painting_like_painting
        FOREIGN KEY (painting_id) REFERENCES paintings (id)
);
