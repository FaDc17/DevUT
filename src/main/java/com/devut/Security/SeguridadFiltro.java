package com.devut.Security;

import java.io.IOException;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.http.HttpHeaders;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;
import com.devut.model.User;
import jakarta.servlet.http.HttpSession;

public class SeguridadFiltro extends OncePerRequestFilter {
    private static final String PREFIJO = "Bearer ";
    private final JwtService jwtService;
    private final UserDetailsServiceImpl userDetailsService;

    public SeguridadFiltro(JwtService jwtService, UserDetailsServiceImpl userDetailsService) {
        this.jwtService = jwtService;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain chain) throws ServletException, IOException {

        String cabecera = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (cabecera != null && cabecera.startsWith(PREFIJO)) {
            try {
                Jwt jwt = jwtService.validar(cabecera.substring(PREFIJO.length()).trim());
                User usuarioActual = userDetailsService.loadUserEntityByEmail(jwt.getSubject());
                validarIdentidadActual(jwt, usuarioActual);
                autenticar(request, userDetailsService.toUserDetails(usuarioActual));
            } catch (JwtException | UsernameNotFoundException ex) {
                SecurityContextHolder.clearContext();
            }
        } else if (cabecera == null || cabecera.isBlank()) {
            autenticarDesdeSesion(request);
        }
        chain.doFilter(request, response);
    }

    private void validarIdentidadActual(Jwt jwt, User usuario) {
        Object uid = jwt.getClaims().get("uid");
        String rol = jwt.getClaimAsString("rol");
        if (!(uid instanceof Number) || ((Number) uid).longValue() != usuario.getId()
                || rol == null || !rol.equals(usuario.getRole().name())) {
            throw new BadJwtException("El usuario o el rol del token ya no está vigente.");
        }
    }

    private void autenticarDesdeSesion(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session == null) return;
        Object email = session.getAttribute("userEmail");
        if (!(email instanceof String) || ((String) email).isBlank()) return;

        try {
            User usuario = userDetailsService.loadUserEntityByEmail((String) email);
            autenticar(request, userDetailsService.toUserDetails(usuario));
        } catch (UsernameNotFoundException ex) {
            SecurityContextHolder.clearContext();
        }
    }

    private void autenticar(HttpServletRequest request, UserDetails usuario) {
        UsernamePasswordAuthenticationToken autenticacion = UsernamePasswordAuthenticationToken
                .authenticated(usuario, null, usuario.getAuthorities());
        autenticacion.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContext contexto = SecurityContextHolder.createEmptyContext();
        contexto.setAuthentication(autenticacion);
        SecurityContextHolder.setContext(contexto);
    }

}
