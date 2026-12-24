package com.devut.service;

import com.devut.model.Event;
import com.devut.model.LumaImportCheckpoint;
import com.devut.repository.EventRepository;
import com.devut.repository.LumaImportCheckpointRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.HttpURLConnection;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fortuna.ical4j.data.CalendarBuilder;
import net.fortuna.ical4j.model.Calendar;
import net.fortuna.ical4j.model.Component;
import net.fortuna.ical4j.model.Property;
import net.fortuna.ical4j.model.component.VEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

@Service
public class LumaImportService {
    private static final Logger log = LoggerFactory.getLogger(LumaImportService.class);
    private static final ZoneId LIMA = ZoneId.of("America/Lima");
    private static final Locale ES = Locale.forLanguageTag("es-PE");
    private static final Pattern LINK = Pattern.compile("https://luma\\.com/[\\w-]+");
    private static final Pattern JSON_LD = Pattern.compile(
            "(?is)<script\\b[^>]*type\\s*=\\s*[\"']application/ld\\+json[\"'][^>]*>(.*?)</script\\s*>");
    private static final Pattern LUMA_DESCRIPTION_PREFIX = Pattern.compile(
            "(?iu)^\\s*(?:únete\\s+a\\s+la\\s+comunidad\\h*\\R\\s*)?(?:grupo\\s+de\\s+whatsapp\\s*:\\s*ingresa\\s+aquí\\h*\\R\\s*)?descripción\\h*(?:\\R|$)");
    private static final ObjectMapper JSON = new ObjectMapper();

    private final EventRepository repository;
    private final EnrichmentQueueService enrichmentQueue;
    private final ExternalDetailService externalDetails;
    private final LumaImportCheckpointRepository checkpoints;
    private final String feedUrl;

    public LumaImportService(EventRepository repository,
                            EnrichmentQueueService enrichmentQueue,
                            ExternalDetailService externalDetails,
                            LumaImportCheckpointRepository checkpoints,
                            @Value("${devut.import.luma-url}") String feedUrl) {
        this.repository = repository;
        this.enrichmentQueue = enrichmentQueue;
        this.externalDetails = externalDetails;
        this.checkpoints = checkpoints;
        this.feedUrl = feedUrl;
    }

    @Scheduled(initialDelay = 10_000, fixedDelay = 86_400_000)
    public void importar() {
        HttpURLConnection conexion = null;
        try {
            Optional<LumaImportCheckpoint> savedCheckpoint = checkpoints.findById("LUMA");
            URLConnection conexionUrl = URI.create(feedUrl).toURL().openConnection();
            if (!(conexionUrl instanceof HttpURLConnection http)) {
                throw new IOException("La URL del calendario de Luma debe usar HTTP o HTTPS");
            }
            HttpURLConnection conexionActual = http;
            conexion = conexionActual;
            conexionActual.setConnectTimeout(10_000);
            conexionActual.setReadTimeout(20_000);
            conexionActual.setUseCaches(false);
            savedCheckpoint.ifPresent(checkpoint -> {
                if (checkpoint.getEtag() != null && !checkpoint.getEtag().isBlank()) {
                    conexionActual.setRequestProperty("If-None-Match", checkpoint.getEtag());
                }
                if (checkpoint.getLastModified() != null && !checkpoint.getLastModified().isBlank()) {
                    conexionActual.setRequestProperty("If-Modified-Since", checkpoint.getLastModified());
                }
            });

            int responseCode = conexionActual.getResponseCode();
            if (responseCode == HttpURLConnection.HTTP_NOT_MODIFIED) {
                log.info("Luma: el calendario no cambió; se omite la importación");
                return;
            }
            if (responseCode >= 400) {
                throw new IOException("Luma respondió HTTP " + responseCode);
            }

            byte[] contenido;
            try (InputStream datos = conexionActual.getInputStream()) {
                contenido = datos.readAllBytes();
            }
            String contentHash = calcularHash(contenido);
            LumaImportCheckpoint checkpoint = savedCheckpoint.orElseGet(LumaImportCheckpoint::new);
            if (contentHash.equals(checkpoint.getContentHash())) {
                if (!Objects.equals(checkpoint.getEtag(), conexionActual.getHeaderField("ETag"))
                        || !Objects.equals(checkpoint.getLastModified(),
                                conexionActual.getHeaderField("Last-Modified"))) {
                    actualizarCheckpoint(checkpoint, conexionActual, contentHash);
                }
                log.info("Luma: el calendario no cambió; se omite la importación");
                return;
            }

            Calendar calendario = new CalendarBuilder().build(new ByteArrayInputStream(contenido));
            List<VEvent> eventos = calendario.getComponents(Component.VEVENT);
            int total = 0;
            for (VEvent evento : eventos) {
                if (guardar(evento)) total++;
            }
            actualizarCheckpoint(checkpoint, conexionActual, contentHash);
            log.info("Luma: {} eventos importados o actualizados", total);
        } catch (Exception e) {
            log.error("No se pudo importar desde Luma", e);
        } finally {
            if (conexion != null) conexion.disconnect();
        }
    }

    private void actualizarCheckpoint(LumaImportCheckpoint checkpoint,
                                      HttpURLConnection conexion,
                                      String contentHash) {
        checkpoint.setSourceKey("LUMA");
        checkpoint.setEtag(conexion.getHeaderField("ETag"));
        checkpoint.setLastModified(conexion.getHeaderField("Last-Modified"));
        checkpoint.setContentHash(contentHash);
        checkpoints.save(checkpoint);
    }

    private String calcularHash(byte[] contenido) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(contenido));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private boolean guardar(VEvent origen) {
        String uid = valor(origen, Property.UID);
        OffsetDateTime inicio = LocalDateTime
                .parse(valor(origen, Property.DTSTART),
                       DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'"))
                .atOffset(ZoneOffset.UTC);

        if (inicio.isBefore(OffsetDateTime.now())) return false;

        String geo = valor(origen, Property.GEO);
        if (!geo.isEmpty() && !estaEnLima(geo)) return false;

        Matcher enlace = LINK.matcher(valor(origen, Property.DESCRIPTION));
        if (!enlace.find()) return false;

        Optional<Event> existente = repository.findBySourceAndExternalId("LUMA", uid);
        Event event = existente.orElseGet(Event::new);

        if (existente.isEmpty()) {
            event.setSource("LUMA");
            event.setExternalId(uid);
            event.setCategory("Datos e IA");
            event.setAccent("#7557ff");
        }

        EventDetails details = obtenerDetalles(enlace.group());
        if (details != null) {
            if (!details.description().isBlank()) {
                event.setDescription(limpiarDescripcion(details.description()));
            }
            if (!details.imageUrl().isBlank()) {
                event.setImageUrl(details.imageUrl());
            }
            if (!details.organizerName().isBlank()) {
                event.setOrganizer(recortar(details.organizerName()));
            }
            event.setOrganizerRegistrationUrl(details.organizerRegistrationUrl().isBlank()
                    ? null
                    : details.organizerRegistrationUrl());
        }

        if (event.getDescription() == null || event.getDescription().isBlank()) {
            event.setDescription("Revisa todos los detalles en la página del evento.");
        }
        if (event.getOrganizer() == null || event.getOrganizer().isBlank()) {
            event.setOrganizer(recortar(organizerFromCalendar(origen)));
        }

        String lugarCalendario = valor(origen, Property.LOCATION);
        String lugarPagina = details == null ? "" : details.location();
        event.setPlace(recortar(normalizeLocation(lugarPagina, lugarCalendario)));

        ZonedDateTime enLima = inicio.atZoneSameInstant(LIMA);
        event.setTitle(recortar(valor(origen, Property.SUMMARY)));
        event.setRegistrationUrl(enlace.group());
        event.setStartsAt(inicio);
        event.setDate(enLima.format(DateTimeFormatter.ofPattern("EEE, d 'de' MMMM", ES)));
        event.setTime(enLima.format(DateTimeFormatter.ofPattern("h:mm a", ES)));
        String descripcion = event.getDescription();
        if (descripcion == null || descripcion.length() < 500) {
            String urlOrganizador = details == null ? "" : details.organizerRegistrationUrl();
            if (!urlOrganizador.isBlank()) {
                String detalle = externalDetails.obtenerTexto(urlOrganizador);
                if (!detalle.isBlank()) event.setSourceDetail(detalle);
            }
        }
        repository.save(event);
        enrichmentQueue.registrar(event);
        return true;
    }

    private EventDetails obtenerDetalles(String url) {
        try {
            URLConnection conexion = URI.create(url).toURL().openConnection();
            conexion.setConnectTimeout(5_000);
            conexion.setReadTimeout(8_000);
            conexion.setRequestProperty("Accept", "text/html");
            conexion.setRequestProperty("User-Agent", "DevUT event importer");
            try (InputStream pagina = conexion.getInputStream()) {
                String html = new String(pagina.readAllBytes(), StandardCharsets.UTF_8);
                EventDetails details = parseEventPage(html);
                String organizerRegistrationUrl = externalDetails.extraerEnlace(html);
                if (details == null) {
                    log.warn("Luma no publicó metadatos JSON-LD para el evento {}", url);
                    return organizerRegistrationUrl.isBlank()
                            ? null
                            : new EventDetails("", "", "", "", organizerRegistrationUrl);
                }
                return new EventDetails(details.description(), details.imageUrl(),
                        details.organizerName(), details.location(), organizerRegistrationUrl);
            }
        } catch (IOException e) {
            log.warn("No se pudieron obtener los detalles del evento de Luma {}", url, e);
            return null;
        }
    }

    static EventDetails parseEventPage(String html) {
        Matcher scripts = JSON_LD.matcher(html);
        while (scripts.find()) {
            try {
                JsonNode event = findEvent(JSON.readTree(scripts.group(1)));
                if (event != null) {
                    return new EventDetails(
                            limpiarDescripcion(text(event.get("description"))),
                            imageUrl(event.get("image")),
                            organizerName(event.get("organizer")),
                            eventLocation(event),
                            "");
                }
            } catch (JsonProcessingException e) {
                log.warn("Luma publicó un bloque JSON-LD inválido", e);
            }
        }
        return null;
    }

    private static String limpiarDescripcion(String description) {
        String cleaned = LUMA_DESCRIPTION_PREFIX.matcher(description).replaceFirst("");
        return cleaned.replace("\r\n", "\n").replace('\r', '\n').trim();
    }

    private static String organizerFromCalendar(VEvent event) {
        return event.getProperty(Property.ORGANIZER)
                .flatMap(property -> property.<net.fortuna.ical4j.model.Parameter>getParameter("CN"))
                .map(net.fortuna.ical4j.model.Parameter::getValue)
                .map(String::trim)
                .orElse("");
    }

    static String normalizeLocation(String pageLocation, String calendarLocation) {
        String location = pageLocation == null || pageLocation.isBlank()
                ? calendarLocation
                : pageLocation;
        if (location == null || location.isBlank() || location.matches("(?i)^https?://.*")) {
            return "VIRTUAL";
        }
        return location.trim();
    }

    private static String eventLocation(JsonNode event) {
        JsonNode location = event.get("location");
        if (isVirtualLocation(location) || isOnlineEvent(event.get("eventAttendanceMode"))) {
            return "VIRTUAL";
        }
        return placeName(location);
    }

    private static boolean isVirtualLocation(JsonNode location) {
        if (location == null || location.isNull()) return false;
        if (location.isArray()) {
            for (JsonNode item : location) {
                if (isVirtualLocation(item)) return true;
            }
            return false;
        }
        return isType(location.get("@type"), "VirtualLocation");
    }

    private static boolean isOnlineEvent(JsonNode attendanceMode) {
        if (attendanceMode == null || attendanceMode.isNull()) return false;
        if (attendanceMode.isArray()) {
            for (JsonNode item : attendanceMode) {
                if (isOnlineEvent(item)) return true;
            }
            return false;
        }
        return attendanceMode.asText().endsWith("OnlineEventAttendanceMode");
    }

    private static String placeName(JsonNode location) {
        if (location == null || location.isNull()) return "";
        if (location.isArray()) {
            for (JsonNode item : location) {
                String name = placeName(item);
                if (!name.isBlank()) return name;
            }
            return "";
        }
        if (location.isTextual()) return text(location);
        if (!location.isObject()) return "";

        Set<String> parts = new LinkedHashSet<>();
        addPart(parts, text(location.get("name")));
        JsonNode address = location.get("address");
        if (address != null && address.isObject()) {
            addPart(parts, text(address.get("streetAddress")));
            addPart(parts, text(address.get("addressLocality")));
            addPart(parts, text(address.get("addressRegion")));
        } else {
            addPart(parts, text(address));
        }
        return String.join(", ", parts);
    }

    private static void addPart(Set<String> parts, String value) {
        String normalized = value.replaceAll("\\s+", " ").trim();
        if (!normalized.isBlank()) parts.add(normalized);
    }

    private static String organizerName(JsonNode organizers) {
        if (organizers == null || organizers.isNull()) return "";
        List<JsonNode> candidates = new ArrayList<>();
        if (organizers.isArray()) {
            organizers.forEach(candidates::add);
        } else {
            candidates.add(organizers);
        }
        for (JsonNode candidate : candidates) {
            if (isType(candidate.get("@type"), "Organization")) {
                String name = text(candidate.get("name"));
                if (!name.isBlank()) return name;
            }
        }
        for (JsonNode candidate : candidates) {
            String name = text(candidate.get("name"));
            if (!name.isBlank()) return name;
        }
        return "";
    }

    private static boolean isType(JsonNode type, String expected) {
        if (type == null || type.isNull()) return false;
        if (type.isArray()) {
            for (JsonNode item : type) {
                if (isType(item, expected)) return true;
            }
            return false;
        }
        String value = type.asText();
        return value.equalsIgnoreCase(expected)
                || value.endsWith("/" + expected)
                || value.endsWith("#" + expected);
    }

    private static JsonNode findEvent(JsonNode node) {
        if (node == null) return null;
        if (node.isArray()) {
            for (JsonNode child : node) {
                JsonNode event = findEvent(child);
                if (event != null) return event;
            }
        } else if (node.isObject()) {
            if (isEventType(node.get("@type"))) return node;
            Iterator<JsonNode> children = node.elements();
            while (children.hasNext()) {
                JsonNode event = findEvent(children.next());
                if (event != null) return event;
            }
        }
        return null;
    }

    private static boolean isEventType(JsonNode type) {
        if (type == null) return false;
        if (type.isArray()) {
            for (JsonNode value : type) {
                if (isEventType(value)) return true;
            }
            return false;
        }
        String value = type.asText();
        return value.equalsIgnoreCase("Event") || value.endsWith("/Event") || value.endsWith("#Event");
    }

    private static String text(JsonNode value) {
        return value == null || value.isNull() ? "" : value.asText("").trim();
    }

    private static String imageUrl(JsonNode image) {
        if (image == null || image.isNull()) return "";
        if (image.isArray()) {
            for (JsonNode item : image) {
                String url = imageUrl(item);
                if (!url.isBlank()) return url;
            }
            return "";
        }
        if (image.isObject()) {
            String url = text(image.get("url"));
            return url.isBlank() ? text(image.get("contentUrl")) : url;
        }
        return text(image);
    }

    private boolean estaEnLima(String geo) {
        String[] partes = geo.split(";");
        double lat = Double.parseDouble(partes[0]);
        double lon = Double.parseDouble(partes[1]);
        return lat > -12.5 && lat < -11.7 && lon > -77.3 && lon < -76.7;
    }

    private String valor(VEvent evento, String nombre) {
        Optional<Property> propiedad = evento.getProperty(nombre);
        return propiedad.map(Property::getValue).orElse("");
    }

    private String recortar(String texto) {
        return recortar(texto, 255);
    }

    private String recortar(String texto, int maximo) {
        return texto.length() > maximo ? texto.substring(0, maximo) : texto;
    }

    record EventDetails(String description, String imageUrl, String organizerName,
                        String location, String organizerRegistrationUrl) {
    }
}