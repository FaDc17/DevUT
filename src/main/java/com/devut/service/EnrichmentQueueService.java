package com.devut.service;

import com.devut.model.Event;
import com.devut.model.EventEnrichment;
import com.devut.repository.EventEnrichmentRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class EnrichmentQueueService {

    private final EventEnrichmentRepository repository;

    public EnrichmentQueueService(EventEnrichmentRepository repository) {
        this.repository = repository;
    }

    /** Deja la ficha como PENDIENTE si el evento es nuevo o cambió su contenido. */
    public void registrar(Event event) {
        String hash = calcularHash(event.getTitle() + "\n"
                + event.getDescription() + "\n" + event.getSourceDetail());

        EventEnrichment ficha = repository.findByEvent_Id(event.getId())
                .orElseGet(EventEnrichment::new);

        if (hash.equals(ficha.getContentHash())) return;

        ficha.setEvent(event);
        ficha.setContentHash(hash);
        ficha.setStatus(EventEnrichment.Status.PENDIENTE);
        ficha.setAttempts(0);
        repository.save(ficha);
    }

    private String calcularHash(String texto) {
        try {
            byte[] bytes = MessageDigest.getInstance("SHA-256")
                    .digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}