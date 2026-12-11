ALTER TABLE users ADD COLUMN registered_at TIMESTAMPTZ;

-- Existing users will have empty field.
ALTER TABLE users ALTER COLUMN registered_at SET DEFAULT CURRENT_TIMESTAMP;
