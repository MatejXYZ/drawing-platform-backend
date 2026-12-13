ALTER TABLE painting_like
    DROP CONSTRAINT fk_painting_like_user,
    ADD CONSTRAINT fk_painting_like_user
        FOREIGN KEY (user_id) REFERENCES users (id) ON DELETE CASCADE;
