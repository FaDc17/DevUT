package com.devut.service;

import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.UserRepository;
import java.util.Locale;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class AdminAccountInitializer implements CommandLineRunner {
    private static final Logger logger = LoggerFactory.getLogger(AdminAccountInitializer.class);

    private final UserRepository users;
    private final BCryptPasswordEncoder passwordEncoder;
    private final String firstName;
    private final String lastName;
    private final String email;
    private final String initialPassword;

    public AdminAccountInitializer(
            UserRepository users,
            BCryptPasswordEncoder passwordEncoder,
            @Value("${app.admin.first-name:}") String firstName,
            @Value("${app.admin.last-name:}") String lastName,
            @Value("${app.admin.email:}") String email,
            @Value("${app.admin.initial-password:}") String initialPassword) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.initialPassword = initialPassword;
    }

    @Override
    @Transactional
    public void run(String... args) {
        if (allBlank(firstName, lastName, email, initialPassword)) {
            logger.warn("Admin bootstrap skipped: ADMIN_FIRST_NAME, ADMIN_LAST_NAME, ADMIN_EMAIL and "
                    + "ADMIN_INITIAL_PASSWORD are not configured.");
            return;
        }
        if (anyBlank(firstName, lastName, email)) {
            throw new IllegalStateException("Admin bootstrap requires ADMIN_FIRST_NAME, ADMIN_LAST_NAME and ADMIN_EMAIL.");
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        User user = users.findByEmail(normalizedEmail).orElseGet(User::new);
        boolean isNewUser = user.getId() == null;
        if (isNewUser && (initialPassword == null || initialPassword.isBlank())) {
            throw new IllegalStateException("ADMIN_INITIAL_PASSWORD is required to create the administrator account.");
        }
        user.setFirstName(firstName.trim());
        user.setLastName(lastName.trim());
        user.setEmail(normalizedEmail);
        user.setRole(UserRole.ADMIN);
        if (isNewUser) {
            user.setPassword(passwordEncoder.encode(initialPassword));
            logger.info("Creating the configured administrator account.");
        } else {
            logger.info("Updating the configured administrator profile; preserving its existing password.");
        }
        users.save(user);
    }

    private boolean allBlank(String... values) {
        for (String value : values) {
            if (value != null && !value.isBlank()) return false;
        }
        return true;
    }

    private boolean anyBlank(String... values) {
        for (String value : values) {
            if (value == null || value.isBlank()) return true;
        }
        return false;
    }
}
