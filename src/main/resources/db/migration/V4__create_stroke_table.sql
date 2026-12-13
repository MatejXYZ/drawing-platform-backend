CREATE TABLE strokes (
    id UUID PRIMARY KEY DEFAULT uuidv7(),
    painting UUID NOT NULL,
    position INTEGER NOT NULL,
    color VARCHAR(7) NOT NULL,
    opacity REAL NOT NULL,
    coordinates JSONB NOT NULL,

    CONSTRAINT fk_stroke_painting
        FOREIGN KEY (painting) REFERENCES paintings (id),

    CONSTRAINT uq_stroke_painting_position
        UNIQUE (painting, position),

    CONSTRAINT chk_stroke_position
        CHECK (position >= 1),

    CONSTRAINT chk_stroke_opacity
        CHECK (opacity BETWEEN 0.0 AND 1.0)
);
