package com.devut.Security;

import com.devut.model.User;
import com.devut.repository.UserRepository;
import java.util.Locale;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

@Service
public class UserDetailsServiceImpl implements UserDetailsService {
    private final UserRepository users;

    // Recibe el repositorio para consultar las cuentas guardadas.
    public UserDetailsServiceImpl(UserRepository users) {
        this.users = users;
    }

    @Override
    // Busca por correo y adapta la cuenta y su rol al formato de Spring Security.
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        return toUserDetails(loadUserEntityByEmail(email));
    }

    public User loadUserEntityByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new UsernameNotFoundException("No se encontró el usuario.");
        }

        return users.findByEmail(email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(() -> new UsernameNotFoundException("No se encontró el usuario."));
    }

    public UserDetails toUserDetails(User user) {
        return org.springframework.security.core.userdetails.User
                .withUsername(user.getEmail())
                .password(user.getPassword())
                .roles(user.getRole().name())
                .build();
    }
}
