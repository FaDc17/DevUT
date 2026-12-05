package com.devut.service;

import com.devut.model.PendingRegistration;
import com.devut.repository.PendingRegistrationRepository;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.UUID;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RegistrationVerificationService {
    private final PendingRegistrationRepository pending;
    private final AuthService auth;
    private final EmailPolicy policy;
    private final VerificationMailSender mail;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();
    private final SecureRandom random = new SecureRandom();

    public RegistrationVerificationService(PendingRegistrationRepository pending, AuthService auth,
            EmailPolicy policy, VerificationMailSender mail) {
        this.pending = pending; this.auth = auth; this.policy = policy; this.mail = mail;
    }

    @Transactional
    public String begin(String first, String last, String email, String password, String repeated) {
        email = policy.normalize(email);
        var validation = auth.validateRegistration(first, last, email, password, repeated);
        if (!validation.successful()) throw new IllegalArgumentException(validation.error());
        PendingRegistration p = pending.lockEmail(email).orElseGet(PendingRegistration::new);
        checkSendLimit(p);
        p.email = email;
        p.challenge = UUID.randomUUID().toString();
        p.firstName = first.trim(); p.lastName = last.trim();
        p.passwordHash = encoder.encode(password);
        send(p);
        return p.challenge;
    }

    @Transactional
    public void resend(String challenge) {
        PendingRegistration p = pending.lockChallenge(challenge).orElseThrow(() ->
                new IllegalArgumentException("Vuelve a iniciar el registro."));
        checkSendLimit(p);
        send(p);
    }

    private void checkSendLimit(PendingRegistration p) {
        Instant now = Instant.now();
        if (p.sentAt != null && now.isBefore(p.sentAt.plusSeconds(60))) {
            throw new IllegalArgumentException("Espera un minuto antes de solicitar otro código.");
        }
        if (p.windowStart == null || !now.isBefore(p.windowStart.plusSeconds(3600))) {
            p.windowStart = now; p.sends = 0;
        }
        if (p.sends >= 5) throw new IllegalArgumentException("Alcanzaste el límite de envíos. Inténtalo dentro de una hora.");
    }

    private void send(PendingRegistration p) {
        String code;
        do {
            code = String.format(java.util.Locale.ROOT, "%06d", random.nextInt(1_000_000));
        } while (p.codeHash != null && encoder.matches(code, p.codeHash));
        p.codeHash = encoder.encode(code);
        p.sentAt = Instant.now(); p.expiresAt = p.sentAt.plusSeconds(600);
        p.attempts = 0; p.sends++;
        pending.saveAndFlush(p);
        // A delivery failure rolls back the new challenge; no usable account is created.
        mail.send(p.email, code);
    }

    @Transactional
    public String verify(String challenge, String code) {
        PendingRegistration p = pending.lockChallenge(challenge).orElse(null);
        if (p == null) return "El registro ya se confirmó o no existe. Inicia sesión o vuelve a registrarte.";
        if (!Instant.now().isBefore(p.expiresAt)) return "El código venció. Solicita uno nuevo.";
        if (p.attempts >= 5) return "Alcanzaste el límite de intentos. Solicita otro código.";
        p.attempts++;
        if (code == null || !code.matches("[0-9]{6}") || !encoder.matches(code, p.codeHash)) {
            return "Código incorrecto. Revisa el correo e inténtalo otra vez.";
        }
        auth.createVerifiedAccount(p.firstName, p.lastName, p.email, p.passwordHash);
        pending.delete(p);
        return null;
    }
}
