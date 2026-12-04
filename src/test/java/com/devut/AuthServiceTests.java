package com.devut;

import com.devut.dto.LoginResult;
import com.devut.model.User;
import com.devut.repository.UserRepository;
import com.devut.service.AuthService;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import static org.mockito.Mockito.*;
import static org.junit.jupiter.api.Assertions.*;

class AuthServiceTests {
    private final AuthService service = new AuthService();
    private final BCryptPasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @Test
    void validatesDemoCredentials() {
        LoginResult valid = service.authenticate("admin", "123456");
        LoginResult invalid = service.authenticate("admin", "incorrecta");
        assertTrue(valid.successful());
        assertTrue(valid.admin());
        assertFalse(invalid.successful());
        assertEquals("Usuario o contraseña incorrectos.", invalid.error());
    }

    @Test
    void validatesRequiredFields() {
        assertEquals("Ingresa tu usuario o correo.", service.authenticate("", "123456").error());
        assertEquals("Ingresa tu contraseña.", service.authenticate("admin", "").error());
    }

    @Test
    void registersAndReturnsDisplayName() {
        LoginResult result = service.register("María", "López", "maria@example.com", "Clave123!", "Clave123!");
        assertTrue(result.successful());
        assertEquals("María López", result.displayName());
        assertTrue(service.authenticate("maria@example.com", "Clave123!").successful());
    }

    @Test
    void storesRegisteredPasswordsAsBcryptHashes() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.empty(), Optional.empty());
        AuthService persistedService = new AuthService(repository);

        LoginResult result = persistedService.register(
                "María", "López", "maria@example.com", "Clave123!", "Clave123!");

        assertTrue(result.successful());
        ArgumentCaptor<User> savedUser = ArgumentCaptor.forClass(User.class);
        verify(repository).save(savedUser.capture());
        String storedPassword = savedUser.getValue().getPassword();
        assertNotEquals("Clave123!", storedPassword);
        assertTrue(passwordEncoder.matches("Clave123!", storedPassword));
    }

    @Test
    void upgradesExistingPlaintextPasswordsOnStartup() {
        UserRepository repository = mock(UserRepository.class);
        User legacyUser = new User();
        legacyUser.setFirstName("María");
        legacyUser.setLastName("López");
        legacyUser.setEmail("maria@example.com");
        legacyUser.setPassword("Clave123!");
        User hashedUser = new User();
        String existingHash = passwordEncoder.encode("OtraClave123!");
        hashedUser.setPassword(existingHash);
        when(repository.findAll()).thenReturn(List.of(legacyUser, hashedUser));
        when(repository.findByEmail("maria@example.com")).thenReturn(Optional.of(legacyUser));
        AuthService persistedService = new AuthService(repository);

        persistedService.afterPropertiesSet();

        assertTrue(passwordEncoder.matches("Clave123!", legacyUser.getPassword()));
        assertEquals(existingHash, hashedUser.getPassword());
        assertTrue(persistedService.authenticate("maria@example.com", "Clave123!").successful());
        verify(repository).saveAll(List.of(legacyUser));
    }
}
