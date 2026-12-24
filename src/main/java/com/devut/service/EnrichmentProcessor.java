package com.devut.service;

import com.devut.model.Event;
import com.devut.model.EventEnrichment;
import com.devut.repository.EventEnrichmentRepository;
import com.devut.repository.EventRepository;
import java.time.OffsetDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.client.HttpClientErrorException;

//xd sirve parar generar las fichas de eventos(pendientes), se conecta con el generador de fichas (GeminiEditorialGenerator) y actualiza la base de datos con el resultado.
@Service
public class EnrichmentProcessor {
    private static final Logger log = LoggerFactory.getLogger(EnrichmentProcessor.class);

    private final EventEnrichmentRepository fichas;
    private final EventRepository eventos;
    private final EditorialGenerator generador;

    public EnrichmentProcessor(EventEnrichmentRepository fichas,
                               EventRepository eventos,
                               EditorialGenerator generador) {
        this.fichas = fichas;
        this.eventos = eventos;
        this.generador = generador;
    }

    @Scheduled(initialDelay = 60_000, fixedDelay = 300_000)
    public void procesarPendientes() {
        if (!generador.disponible()) return;

        for (EventEnrichment ficha : fichas.findTop10ByStatusOrderByIdAsc(EventEnrichment.Status.PENDIENTE)) {
            Event event = eventos.findById(ficha.getEventId()).orElse(null);
            if (event == null) continue;

            try {
                EditorialGenerator.Ficha resultado = generador.generar(event);
                ficha.setEventType(resultado.tipoEvento());
                ficha.setBlocksJson(resultado.bloquesJson());
                ficha.setStatus(EventEnrichment.Status.GENERADA);
                ficha.setGeneratedAt(OffsetDateTime.now());
                log.info("Ficha generada para el evento {}", event.getId());
            } catch (HttpClientErrorException.TooManyRequests e) {
                log.warn("Límite de Gemini alcanzado; se reintentará luego");
                return;
            } catch (Exception e) {
                ficha.setAttempts(ficha.getAttempts() + 1);
                if (ficha.getAttempts() >= 3) ficha.setStatus(EventEnrichment.Status.ERROR);
                log.error("Falló la ficha del evento {}: {}", event.getId(), e.getMessage());
            }
            fichas.save(ficha);

            try {
                Thread.sleep(5_000); // respeta el límite por minuto del plan gratis
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return;
            }
        }
    }
}