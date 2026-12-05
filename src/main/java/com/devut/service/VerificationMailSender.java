package com.devut.service;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
public class VerificationMailSender {
    private final ObjectProvider<JavaMailSender> sender;
    private final String from;
    private final boolean enabled;

    public VerificationMailSender(ObjectProvider<JavaMailSender> sender,
            @Value("${app.mail.from:}") String from,
            @Value("${app.mail.enabled:false}") boolean enabled) {
        this.sender = sender;
        this.from = from;
        this.enabled = enabled;
    }

    public void send(String email, String code) {
        JavaMailSender mail = sender.getIfAvailable();
        if (!enabled || from.isBlank() || mail == null) {
            throw new IllegalStateException("Email delivery is not configured");
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(email);
        message.setSubject("Confirma tu correo en DEVUT");
        message.setText("Tu código de verificación es: " + code
                + "\n\nVence en 10 minutos y solo puede usarse una vez."
                + "\nSi no solicitaste crear una cuenta en DEVUT, ignora este mensaje.");
        mail.send(message);
    }
}
