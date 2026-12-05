package com.devut;

import com.devut.Security.UserDetailsServiceImpl;
import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.UserRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class UserDetailsServiceImplTests {
    @Test
    void loadsAdminByNormalizedEmailWithRoleAuthority() {
        UserRepository repository = mock(UserRepository.class);
        User admin = new User();
        admin.setEmail("admin@example.com");
        admin.setPassword("$2a$10$encodedPassword");
        admin.setRole(UserRole.ADMIN);
        when(repository.findByEmail("admin@example.com")).thenReturn(Optional.of(admin));

        UserDetails details = new UserDetailsServiceImpl(repository)
                .loadUserByUsername(" ADMIN@EXAMPLE.COM ");

        assertEquals("admin@example.com", details.getUsername());
        assertEquals(admin.getPassword(), details.getPassword());
        assertTrue(details.getAuthorities().stream()
                .anyMatch(authority -> authority.getAuthority().equals("ROLE_ADMIN")));
        verify(repository).findByEmail("admin@example.com");
    }

    @Test
    void rejectsUnknownEmail() {
        UserRepository repository = mock(UserRepository.class);
        when(repository.findByEmail("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class, () ->
                new UserDetailsServiceImpl(repository).loadUserByUsername("missing@example.com"));
    }
}
