CREATE TABLE IF NOT EXISTS note (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(100)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0),
    CONSTRAINT note_description_not_blank CHECK (LENGTH(TRIM(description)) > 0)
);

-- REQ-005 (AD-02): idempotency keys for note creation. Additive; rows are purged after 24 hours.
CREATE TABLE IF NOT EXISTS create_request (
    request_key         VARCHAR(64) PRIMARY KEY,
    note_id             BIGINT      NOT NULL,
    request_fingerprint CHAR(64)    NOT NULL,
    created_at          TIMESTAMP   NOT NULL,
    FOREIGN KEY (note_id) REFERENCES note(id) ON DELETE CASCADE
);
