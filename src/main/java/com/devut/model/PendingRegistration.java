package com.devut.model;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "pending_registrations")
public class PendingRegistration {
    @Id @Column(length = 254) public String email;
    @Column(nullable = false, unique = true, length = 36) public String challenge;
    @Column(nullable = false) public String firstName;
    @Column(nullable = false) public String lastName;
    @Column(nullable = false, length = 60) public String passwordHash;
    @Column(nullable = false, length = 60) public String codeHash;
    @Column(nullable = false) public Instant expiresAt;
    @Column(nullable = false) public Instant sentAt;
    @Column(nullable = false) public Instant windowStart;
    @Column(nullable = false) public int sends;
    @Column(nullable = false) public int attempts;
}
