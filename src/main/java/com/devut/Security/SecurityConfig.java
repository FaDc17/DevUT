package com.devut.Security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

@Configuration
public class SecurityConfig {
    @Bean
    public BCryptPasswordEncoder passwordEncoder() {

        return new BCryptPasswordEncoder();
    }


    @Bean
    // Registra el filtro de seguridad como componente de Spring.
    public SeguridadFiltro seguridadFiltro() {
        return new SeguridadFiltro();
    }

}
