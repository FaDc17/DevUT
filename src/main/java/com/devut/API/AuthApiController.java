package com.devut.API;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpStatus;
import java.util.Map;
import com.devut.dto.LoginResult;
import com.devut.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthApiController {
    private final AuthService authService;

    public AuthApiController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    // Autentica al usuario y devuelve el resultado del inicio de sesión.
    public ResponseEntity<?> login(@RequestBody Map<String, String> solicitud) {
        String correo = solicitud.get("correo");
        if (correo == null) {
            correo = solicitud.get("email");
        }

        LoginResult resultado = authService.authenticate(correo, solicitud.get("password"));
        if (!resultado.successful()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("error", resultado.error()));
        }
        return ResponseEntity.ok(resultado);

        
    }
}
