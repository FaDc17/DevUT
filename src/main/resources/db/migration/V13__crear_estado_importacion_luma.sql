CREATE TABLE IF NOT EXISTS luma_import_checkpoints (
    source_key VARCHAR(50) PRIMARY KEY,
    etag TEXT,
    last_modified TEXT,
    content_hash VARCHAR(64) NOT NULL
);
