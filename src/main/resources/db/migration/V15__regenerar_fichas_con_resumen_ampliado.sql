UPDATE fichas_eventos
SET estado = 'PENDIENTE',
    intentos = 0
WHERE estado = 'GENERADA';
