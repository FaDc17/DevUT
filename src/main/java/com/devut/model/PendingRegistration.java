package com.devut.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "pending_registrations")
public class PendingRegistration {
    @Id @Column(name = "correo", length = 254) public String email;
    @Column(name = "desafio", nullable = false, unique = true, length = 36) public String challenge;
    @Column(name = "nombre", nullable = false) public String firstName;
    @Column(name = "apellido", nullable = false) public String lastName;
    @Column(name = "hash_contrasena", nullable = false, length = 60) public String passwordHash;
    @Column(name = "hash_codigo", nullable = false, length = 60) public String codeHash;
    @Column(name = "expira_en", nullable = false) public Instant expiresAt;
    @Column(name = "enviado_en", nullable = false) public Instant sentAt;
    @Column(name = "inicio_ventana", nullable = false) public Instant windowStart;
    @Column(name = "envios", nullable = false) public int sends;
    @Column(name = "intentos", nullable = false) public int attempts;
}
