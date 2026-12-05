package com.devut.dto;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Email;

// Cuerpo JSON de POST /api/auth/login.
public record LoginRequest(
        @NotBlank(message = "El correo es obligatorio.")
        @Email(message = "Ingresa un correo electrónico válido.") String correo,
        @NotBlank(message = "La contraseña es obligatoria.") String password) {
}
