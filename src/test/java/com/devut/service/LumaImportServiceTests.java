package com.devut.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class LumaImportServiceTests {
    @Test
    void readsCleanDescriptionImageOrganizerAndVirtualLocationFromLumaJsonLd() {
        String html = """
                <script type="application/ld+json">
                {
                  "@type": "Event",
                  "eventAttendanceMode": "https://schema.org/OnlineEventAttendanceMode",
                  "description": "Únete a la comunidad\\nGrupo de whatsapp: ingresa aquí\\nDescripción\\nUna descripción completa del evento.",
                  "image": [
                    "https://images.lumacdn.com/event-covers/cover.png",
                    "https://images.lumacdn.com/event-social/social.png"
                  ],
                  "organizer": [
                    {"@type": "Organization", "name": "IA Labs Sessions"},
                    {"@type": "Person", "name": "Mayckol Cruzado"}
                  ],
                  "location": {"@type": "VirtualLocation", "name": "Online Event"}
                }
                </script>
                """;

        LumaImportService.EventDetails details = LumaImportService.parseEventPage(html);

        assertNotNull(details);
        assertEquals("Una descripción completa del evento.", details.description());
        assertEquals("https://images.lumacdn.com/event-covers/cover.png", details.imageUrl());
        assertEquals("IA Labs Sessions", details.organizerName());
        assertEquals("VIRTUAL", details.location());
    }

    @Test
    void findsEventMetadataInsideJsonLdGraph() {
        String html = """
                <script type="application/ld+json">
                {
                  "@graph": [
                    {
                      "@type": "Event",
                      "description": "Descripción dentro del grafo.",
                      "image": {"contentUrl": "https://images.lumacdn.com/cover.png"},
                      "location": {
                        "@type": "Place",
                        "name": "Centro de Convenciones",
                        "address": {
                          "@type": "PostalAddress",
                          "streetAddress": "Av. Arequipa 123",
                          "addressLocality": "Miraflores",
                          "addressRegion": "Lima"
                        }
                      },
                      "organizer": {"@type": "Person", "name": "Ada Organizer"}
                    }
                  ]
                }
                </script>
                """;

        LumaImportService.EventDetails details = LumaImportService.parseEventPage(html);

        assertNotNull(details);
        assertEquals("Descripción dentro del grafo.", details.description());
        assertEquals("https://images.lumacdn.com/cover.png", details.imageUrl());
        assertEquals("Ada Organizer", details.organizerName());
        assertEquals("Centro de Convenciones, Av. Arequipa 123, Miraflores, Lima", details.location());
    }

    @Test
    void usesVirtualWhenCalendarHasNoPublicAddress() {
        assertEquals("VIRTUAL", LumaImportService.normalizeLocation("", "https://luma.com/event/123"));
        assertEquals("Miraflores", LumaImportService.normalizeLocation("", "Miraflores"));
    }
}
