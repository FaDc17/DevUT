package com.devut.service;

import jakarta.mail.internet.InternetAddress;
import java.io.*;
import java.net.IDN;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.stream.Collectors;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;

@Component
public class EmailPolicy {
    private final Set<String> disposable;

    public EmailPolicy() throws IOException {
        try (var reader = new BufferedReader(new InputStreamReader(
                new ClassPathResource("email/disposable-domains.txt").getInputStream(), StandardCharsets.UTF_8))) {
            disposable = reader.lines().map(String::trim).filter(s -> !s.isEmpty() && !s.startsWith("#"))
                    .collect(Collectors.toUnmodifiableSet());
        }
    }

    public String normalize(String input) {
        if (input == null || input.length() > 254) throw new IllegalArgumentException("Ingresa un correo válido.");
        String value = input.trim().toLowerCase(Locale.ROOT);
        try {
            int at = value.lastIndexOf('@');
            if (at < 1 || at > 64 || value.indexOf('@') != at) throw new IllegalArgumentException();
            String domain = IDN.toASCII(value.substring(at + 1), IDN.USE_STD3_ASCII_RULES);
            value = value.substring(0, at) + "@" + domain;
            InternetAddress parsed = new InternetAddress(value, true);
            parsed.validate();
            if (value.length() > 254 || !value.equals(parsed.getAddress()) || parsed.getPersonal() != null
                    || !domain.contains(".") || domain.endsWith(".") || value.chars().anyMatch(Character::isWhitespace)
                    || value.contains("<") || value.contains(">")) {
                throw new IllegalArgumentException();
            }
            for (String part = domain; part.contains("."); part = part.substring(part.indexOf('.') + 1)) {
                if (disposable.contains(part)) {
                    throw new DisposableEmailException();
                }
            }
            return value;
        } catch (DisposableEmailException e) {
            throw new IllegalArgumentException("Usa un correo personal, institucional o de empresa. No aceptamos correos temporales.");
        } catch (Exception e) {
            throw new IllegalArgumentException("Ingresa un correo electrónico válido.");
        }
    }
    private static class DisposableEmailException extends RuntimeException { }
}
