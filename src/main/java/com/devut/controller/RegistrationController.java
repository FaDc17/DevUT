package com.devut.controller;

import com.devut.service.RegistrationRateLimiter;
import com.devut.service.RegistrationVerificationService;
import jakarta.servlet.http.*;
import java.security.MessageDigest;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class RegistrationController {
    private final RegistrationVerificationService verification;
    private final RegistrationRateLimiter limiter;

    public RegistrationController(RegistrationVerificationService verification, RegistrationRateLimiter limiter) {
        this.verification = verification; this.limiter = limiter;
    }

    @GetMapping("/register")
    public String register(HttpSession session, Model model) {
        csrf(session, model);
        return "register";
    }

    @PostMapping("/register")
    public String register(@RequestParam(defaultValue = "") String firstName,
            @RequestParam(defaultValue = "") String lastName, @RequestParam(defaultValue = "") String username,
            @RequestParam(defaultValue = "") String password, @RequestParam(defaultValue = "") String repeatedPassword,
            @RequestParam(defaultValue = "") String csrf, HttpServletRequest request, RedirectAttributes flash) {
        HttpSession session = request.getSession();
        if (!validCsrf(session, csrf)) return error(flash, "/register", "La sesión venció. Recarga la página.");
        if (!limiter.allow(request.getRemoteAddr())) return error(flash, "/register", "Demasiadas solicitudes. Inténtalo dentro de una hora.");
        try {
            String challenge = verification.begin(firstName, lastName, username, password, repeatedPassword);
            session.setAttribute("registrationChallenge", challenge);
            session.setAttribute("registrationEmail", username.trim());
            return "redirect:/verify-email";
        } catch (IllegalArgumentException e) {
            return error(flash, "/register", e.getMessage());
        } catch (Exception e) {
            return error(flash, "/register", "No se pudo enviar el código. Inténtalo más tarde o contacta al administrador.");
        }
    }

    @GetMapping("/verify-email")
    public String verify(HttpSession session, Model model) {
        if (session.getAttribute("registrationChallenge") == null) return "redirect:/register";
        csrf(session, model);
        model.addAttribute("email", session.getAttribute("registrationEmail"));
        return "verify-email";
    }

    @PostMapping("/verify-email")
    public String verify(@RequestParam(defaultValue = "") String code, @RequestParam(defaultValue = "") String csrf,
            HttpSession session, RedirectAttributes flash) {
        if (!validCsrf(session, csrf)) return error(flash, "/verify-email", "La sesión venció. Recarga la página.");
        String challenge = (String) session.getAttribute("registrationChallenge");
        if (challenge == null) return "redirect:/register";
        try {
            String error = verification.verify(challenge, code);
            if (error != null) return error(flash, "/verify-email", error);
            session.invalidate();
            flash.addFlashAttribute("success", "Correo confirmado. Ya puedes iniciar sesión.");
            return "redirect:/login";
        } catch (Exception e) {
            return error(flash, "/verify-email", "No se pudo confirmar el registro. Inténtalo de nuevo.");
        }
    }

    @PostMapping("/verify-email/resend")
    public String resend(@RequestParam(defaultValue = "") String csrf, HttpServletRequest request, RedirectAttributes flash) {
        HttpSession session = request.getSession();
        if (!validCsrf(session, csrf)) return error(flash, "/verify-email", "La sesión venció. Recarga la página.");
        String challenge = (String) session.getAttribute("registrationChallenge");
        if (challenge == null) return "redirect:/register";
        if (!limiter.allow(request.getRemoteAddr())) return error(flash, "/verify-email", "Demasiadas solicitudes. Inténtalo dentro de una hora.");
        try {
            verification.resend(challenge);
            flash.addFlashAttribute("success", "Enviamos un nuevo código. El anterior ya no sirve.");
            return "redirect:/verify-email";
        } catch (IllegalArgumentException e) {
            return error(flash, "/verify-email", e.getMessage());
        } catch (Exception e) {
            return error(flash, "/verify-email", "No se pudo reenviar el código. Inténtalo más tarde.");
        }
    }

    private void csrf(HttpSession session, Model model) {
        if (session.getAttribute("registrationCsrf") == null) session.setAttribute("registrationCsrf", UUID.randomUUID().toString());
        model.addAttribute("csrf", session.getAttribute("registrationCsrf"));
    }
    private boolean validCsrf(HttpSession session, String supplied) {
        String expected = (String) session.getAttribute("registrationCsrf");
        return expected != null && MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8), supplied.getBytes(StandardCharsets.UTF_8));
    }
    private String error(RedirectAttributes flash, String path, String message) {
        flash.addFlashAttribute("error", message);
        return "redirect:" + path;
    }
}
