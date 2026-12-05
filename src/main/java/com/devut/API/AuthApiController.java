package com.devut.API;
import java.util.Map;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.security.core.Authentication;

import com.devut.model.User;
import com.devut.repository.UserRepository;
import com.devut.Security.JwtService;
import com.devut.dto.LoginRequest;
import com.devut.dto.TokenResponse;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {

    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final UserRepository userRepository;

    public AuthApiController(
            AuthenticationManager authenticationManager,
            JwtService jwtService,
            UserRepository userRepository) {
        this.authenticationManager = authenticationManager;
        this.jwtService = jwtService;
        this.userRepository = userRepository;
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@Valid @RequestBody LoginRequest solicitud) {
        try {
            Authentication autenticacion = authenticationManager.authenticate(
                    UsernamePasswordAuthenticationToken.unauthenticated(
                            solicitud.correo(),
                            solicitud.password()
                    )
            );

            String correo = autenticacion.getName();

            User usuario = userRepository.findByEmail(correo)
                    .orElseThrow(() -> new UsernameNotFoundException(
                            "No se encontró el usuario."
                    ));

            return ResponseEntity.ok(new TokenResponse(
                    jwtService.generar(usuario),
                    "Bearer",
                    jwtService.getSegundosExpiracion(),
                    usuario.getEmail(),
                    usuario.getRole().name()
            ));

        } catch (AuthenticationException ex) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", "Correo o contraseña incorrectos."));
        }
    }
}
