ALTER TABLE strokes
    DROP CONSTRAINT fk_stroke_painting,
    ADD CONSTRAINT fk_stroke_painting
        FOREIGN KEY (painting) REFERENCES paintings (id) ON DELETE CASCADE;

ALTER TABLE painting_like
    DROP CONSTRAINT fk_painting_like_painting,
    ADD CONSTRAINT fk_painting_like_painting
        FOREIGN KEY (painting_id) REFERENCES paintings (id) ON DELETE CASCADE;
