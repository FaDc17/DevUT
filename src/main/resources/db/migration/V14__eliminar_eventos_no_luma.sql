DELETE FROM event_comments
WHERE evento_id IN (
    SELECT id
    FROM events
    WHERE fuente IS NULL OR UPPER(fuente) <> 'LUMA'
);

DELETE FROM user_events
WHERE evento_id IN (
    SELECT id
    FROM events
    WHERE fuente IS NULL OR UPPER(fuente) <> 'LUMA'
);

DELETE FROM fichas_eventos
WHERE evento_id IN (
    SELECT id
    FROM events
    WHERE fuente IS NULL OR UPPER(fuente) <> 'LUMA'
);

DELETE FROM events
WHERE fuente IS NULL OR UPPER(fuente) <> 'LUMA';
