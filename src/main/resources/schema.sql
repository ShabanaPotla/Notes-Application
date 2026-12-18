-- Notes: one row per note. The CHECK constraints are a database backstop for REQ-024/REQ-025 (BR-001, BR-002).
-- The application validator is the primary and stricter rule; TRIM here only handles plain spaces.
CREATE TABLE IF NOT EXISTS note (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(100)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0),
    CONSTRAINT note_description_not_blank CHECK (LENGTH(TRIM(description)) > 0)
);

-- REQ-005: one row per keyed create (duplicate-safe create). Rows are removed with their note (ON DELETE CASCADE);
-- there is no time-based purge. created_at is informational (UTC wall-clock time, written by the application).
CREATE TABLE IF NOT EXISTS create_request (
    request_key         VARCHAR(64) PRIMARY KEY,
    note_id             BIGINT      NOT NULL,
    request_fingerprint CHAR(64)    NOT NULL,
    created_at          TIMESTAMP   NOT NULL,
    FOREIGN KEY (note_id) REFERENCES note(id) ON DELETE CASCADE
);
