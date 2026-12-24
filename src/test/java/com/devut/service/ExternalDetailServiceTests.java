package com.devut.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ExternalDetailServiceTests {
    private final ExternalDetailService service = new ExternalDetailService();

    @Test
    void extractsAndPrioritizesOrganizerRegistrationLinkWithoutFetchingItsPage() {
        String html = """
                <a href="https://8.8.8.8/registro">Registro general</a>
                <a href="https://1.1.1.1/eventos/123?utm_source=luma">Inscripción</a>
                <a href="https://instagram.com/organizador/evento">Instagram</a>
                """;

        assertEquals("https://1.1.1.1/eventos/123?utm_source=luma",
                service.extraerEnlace(html));
    }

    @Test
    void returnsEmptyWhenLumaHasNoExternalOrganizerLink() {
        assertEquals("", service.extraerEnlace(
                "<a href=\"https://luma.com/evento/123\">Evento</a>"));
    }
}
