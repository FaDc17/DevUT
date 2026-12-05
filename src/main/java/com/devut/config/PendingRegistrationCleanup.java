package com.devut.config;

import com.devut.repository.PendingRegistrationRepository;
import java.time.Instant;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.*;
import org.springframework.transaction.annotation.Transactional;

@Configuration
@EnableScheduling
public class PendingRegistrationCleanup {
    private final PendingRegistrationRepository pending;
    public PendingRegistrationCleanup(PendingRegistrationRepository pending) { this.pending = pending; }

    @Scheduled(fixedDelay = 3600000, initialDelay = 3600000)
    @Transactional
    public void cleanup() { pending.removeExpiredBefore(Instant.now().minusSeconds(86400)); }
}
