CREATE TABLE IF NOT EXISTS note (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    title       VARCHAR(100)  NOT NULL,
    description VARCHAR(1000) NOT NULL,
    CONSTRAINT note_title_not_blank CHECK (LENGTH(TRIM(title)) > 0),
    CONSTRAINT note_description_not_blank CHECK (LENGTH(TRIM(description)) > 0)
);
