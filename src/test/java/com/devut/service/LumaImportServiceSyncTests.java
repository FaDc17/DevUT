package com.devut.service;

import com.devut.model.LumaImportCheckpoint;
import com.devut.repository.EventRepository;
import com.devut.repository.LumaImportCheckpointRepository;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LumaImportServiceSyncTests {
    @Mock
    private EventRepository events;
    @Mock
    private EnrichmentQueueService enrichmentQueue;
    @Mock
    private ExternalDetailService externalDetails;
    @Mock
    private LumaImportCheckpointRepository checkpoints;

    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void skipsCalendarProcessingWhenItsContentHashIsUnchanged() throws Exception {
        String feed = "unchanged feed";
        LumaImportCheckpoint checkpoint = checkpoint(hash(feed), null);
        when(checkpoints.findById("LUMA")).thenReturn(Optional.of(checkpoint));
        String feedUrl = serve(feed, null, new AtomicBoolean());

        service(feedUrl).importar();

        verifyNoInteractions(events, enrichmentQueue, externalDetails);
        verify(checkpoints, never()).save(checkpoint);
    }

    @Test
    void sendsConditionalRequestAndSkipsWhenLumaReturnsNotModified() throws Exception {
        String feed = "unchanged feed";
        LumaImportCheckpoint checkpoint = checkpoint(hash(feed), "\"etag-1\"");
        when(checkpoints.findById("LUMA")).thenReturn(Optional.of(checkpoint));
        AtomicBoolean conditionalRequestReceived = new AtomicBoolean();
        String feedUrl = serve(feed, "\"etag-1\"", conditionalRequestReceived);

        service(feedUrl).importar();

        assertTrue(conditionalRequestReceived.get());
        verifyNoInteractions(events, enrichmentQueue, externalDetails);
        verify(checkpoints, never()).save(checkpoint);
    }

    @Test
    void updatesCheckpointAndProcessesFeedWhenContentChanges() throws Exception {
        String feed = """
                BEGIN:VCALENDAR
                VERSION:2.0
                PRODID:-//DEVUT tests//EN
                END:VCALENDAR
                """.replace("\n", "\r\n");
        LumaImportCheckpoint checkpoint = checkpoint(hash("previous feed"), "\"etag-1\"");
        when(checkpoints.findById("LUMA")).thenReturn(Optional.of(checkpoint));
        String feedUrl = serve(feed, "\"etag-2\"", new AtomicBoolean());

        service(feedUrl).importar();

        assertEquals(hash(feed), checkpoint.getContentHash());
        assertEquals("\"etag-2\"", checkpoint.getEtag());
        verify(checkpoints).save(checkpoint);
    }

    private LumaImportService service(String feedUrl) {
        return new LumaImportService(events, enrichmentQueue, externalDetails, checkpoints, feedUrl);
    }

    private LumaImportCheckpoint checkpoint(String contentHash, String etag) {
        LumaImportCheckpoint checkpoint = new LumaImportCheckpoint();
        checkpoint.setSourceKey("LUMA");
        checkpoint.setContentHash(contentHash);
        checkpoint.setEtag(etag);
        return checkpoint;
    }

    private String serve(String feed, String etag, AtomicBoolean conditionalRequestReceived)
            throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ics", exchange -> respond(exchange, feed, etag, conditionalRequestReceived));
        server.start();
        return "http://127.0.0.1:" + server.getAddress().getPort() + "/ics";
    }

    private void respond(HttpExchange exchange,
                         String feed,
                         String etag,
                         AtomicBoolean conditionalRequestReceived) throws IOException {
        if (etag != null && etag.equals(exchange.getRequestHeaders().getFirst("If-None-Match"))) {
            conditionalRequestReceived.set(true);
            exchange.sendResponseHeaders(304, -1);
        } else {
            byte[] body = feed.getBytes(StandardCharsets.UTF_8);
            if (etag != null) exchange.getResponseHeaders().set("ETag", etag);
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
        }
        exchange.close();
    }

    private String hash(String content) throws Exception {
        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(content.getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest);
    }
}
