ALTER TABLE events
    ADD COLUMN IF NOT EXISTS url_registro VARCHAR(500),
    ADD COLUMN IF NOT EXISTS fuente VARCHAR(20),
    ADD COLUMN IF NOT EXISTS id_externo VARCHAR(255),
    ADD COLUMN IF NOT EXISTS inicio TIMESTAMPTZ;

CREATE UNIQUE INDEX IF NOT EXISTS uk_events_fuente_id_externo
    ON events (fuente, id_externo);
