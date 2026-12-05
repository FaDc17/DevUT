package com.devut;

import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.UserRepository;
import com.devut.service.AdminAccountInitializer;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminAccountInitializerTests {
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void createsConfiguredAdminWithBcryptPassword() throws Exception {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findByEmail("devut.oficial@gmail.com")).thenReturn(Optional.empty());
        AdminAccountInitializer initializer = new AdminAccountInitializer(
                repository, passwordEncoder, "Admin", "Dc",
                "devut.oficial@gmail.com", "AdminSecure123!");

        initializer.run();

        var saved = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(repository).save(saved.capture());
        User user = saved.getValue();
        assertEquals("Admin", user.getFirstName());
        assertEquals("Dc", user.getLastName());
        assertEquals("devut.oficial@gmail.com", user.getEmail());
        assertEquals(UserRole.ADMIN, user.getRole());
        assertNotEquals("AdminSecure123!", user.getPassword());
        assertTrue(passwordEncoder.matches("AdminSecure123!", user.getPassword()));
    }

    @Test
    void preservesExistingAdminPasswordOnRestart() throws Exception {
        UserRepository repository = mock(UserRepository.class);
        User existing = new User();
        existing.setId(12L);
        String existingHash = passwordEncoder.encode("ChangedLater123!");
        existing.setPassword(existingHash);
        when(repository.findByEmail("devut.oficial@gmail.com")).thenReturn(Optional.of(existing));
        AdminAccountInitializer initializer = new AdminAccountInitializer(
                repository, passwordEncoder, "Admin", "Dc",
                "devut.oficial@gmail.com", "InitialSecure123!");

        initializer.run();

        verify(repository).save(existing);
        assertEquals(existingHash, existing.getPassword());
        assertEquals(UserRole.ADMIN, existing.getRole());
    }
}
