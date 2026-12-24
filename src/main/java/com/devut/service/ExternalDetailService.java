package com.devut.service;

import java.io.IOException;
import java.net.InetAddress;
import java.net.URI;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/** Extrae el enlace externo del organizador y, cuando se necesita, lee el texto enlazado. */
@Service
public class ExternalDetailService {
    private static final Logger log = LoggerFactory.getLogger(ExternalDetailService.class);
    private static final Pattern HREF_EN_JSON =
            Pattern.compile("\"href\"\\s*:\\s*\"(https://[^\"\\\\]+)\"");
    private static final List<String> IGNORADOS = List.of(
            "luma.com", "lu.ma", "lumacdn.com", "google.com", "goo.gl", "apple.com",
            "facebook.com", "instagram.com", "linkedin.com", "twitter.com", "x.com",
            "youtube.com", "tiktok.com", "whatsapp.com", "wa.me", "t.me");
    private static final int MAXIMO = 8_000;

    public String extraerEnlace(String htmlLuma) {
        Document luma = Jsoup.parse(htmlLuma);
        Set<String> enlaces = new LinkedHashSet<>();
        for (Element a : luma.select("a[href^=https://]")) {
            enlaces.add(a.attr("href"));
        }
        Matcher json = HREF_EN_JSON.matcher(luma.outerHtml().replace("\\/", "/"));
        while (json.find()) {
            enlaces.add(json.group(1));
        }

        return enlaces.stream()
                .filter(this::esExterno)
                .sorted((a, b) -> Boolean.compare(
                        b.contains("utm_source=luma"), a.contains("utm_source=luma")))
                .findFirst()
                .orElse("");
    }

    public String obtenerTexto(String urlExterno) {
        if (urlExterno == null || !urlExterno.startsWith("https://") || !esExterno(urlExterno)) {
            return "";
        }
        try {
            log.info("Leyendo detalle externo: {}", urlExterno);
            Document pagina = descargar(urlExterno);
            pagina.select("script, style, nav, header, footer, form").remove();
            String texto = pagina.body().text();
            return texto.length() > MAXIMO ? texto.substring(0, MAXIMO) : texto;
        } catch (IOException | IllegalArgumentException e) {
            log.warn("No se pudo leer el detalle de {}: {}", urlExterno, e.getMessage());
            return "";
        }
    }

    private boolean esExterno(String url) {
        try {
            URI uri = URI.create(url);
            String host = uri.getHost();
            String path = uri.getPath();
            if (host == null || path == null || path.length() <= 1) return false;
            if (IGNORADOS.stream().anyMatch(d -> host.equals(d) || host.endsWith("." + d))) {
                return false;
            }
            // Evita que un enlace apunte a la red interna del servidor XD
            InetAddress ip = InetAddress.getByName(host);
            return !(ip.isLoopbackAddress() || ip.isSiteLocalAddress()
                    || ip.isLinkLocalAddress() || ip.isAnyLocalAddress());
        } catch (IOException | IllegalArgumentException e) {
            return false;
        }
    }

    private Document descargar(String url) throws IOException {
        return Jsoup.connect(url)
                .userAgent("DevUT event importer")
                .timeout(8_000)
                .get();
    }
}
