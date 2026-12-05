package com.devut;

import com.devut.model.PendingRegistration;
import com.devut.repository.*;
import com.devut.service.*;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@SpringBootTest(properties = {
    "spring.datasource.url=jdbc:h2:mem:registration_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
    "spring.datasource.username=sa", "spring.datasource.password=", "spring.flyway.enabled=false",
    "app.jwt.secret=devut-test-secret-key-that-is-at-least-32-bytes",
    "app.admin.first-name=", "app.admin.last-name=", "app.admin.email=", "app.admin.initial-password="
})
@AutoConfigureMockMvc
class RegistrationVerificationTests {
    @Autowired RegistrationVerificationService registration;
    @Autowired PendingRegistrationRepository pending;
    @Autowired UserRepository users;
    @Autowired AuthService auth;
    @Autowired EmailPolicy policy;
    @Autowired MockMvc mvc;
    @MockBean VerificationMailSender mail;
    final AtomicReference<String> code = new AtomicReference<>();
    final String email = "person@gmail.com";

    @BeforeEach void setup() {
        pending.deleteAll(); users.deleteAll();
        doAnswer(invocation -> { code.set(invocation.getArgument(1)); return null; }).when(mail).send(anyString(), anyString());
    }

    String begin() { return registration.begin("Ana", "Pérez", email, "Clave123!", "Clave123!"); }

    @Test void accountOnlyExistsAfterCorrectCodeAndCodeCannotBeReused() {
        String challenge = begin();
        assertFalse(users.findByEmail(email).isPresent());
        assertFalse(auth.authenticate(email, "Clave123!").successful());
        PendingRegistration p = pending.findById(email).orElseThrow();
        assertNotEquals(code.get(), p.codeHash);
        assertNotEquals("Clave123!", p.passwordHash);
        assertNotNull(registration.verify(challenge, "bad"));
        assertNull(registration.verify(challenge, code.get()));
        assertTrue(auth.authenticate(email, "Clave123!").successful());
        assertNotNull(registration.verify(challenge, code.get()));
        assertEquals(1, users.count());
        assertFalse(auth.updateProfile(email, "Ana", "Pérez", "unverified@outlook.com"));
    }

    @Test void expiredAndExhaustedCodesCannotActivateAccounts() {
        String challenge = begin();
        for (int i = 0; i < 5; i++) assertNotNull(registration.verify(challenge, "bad"));
        assertNotNull(registration.verify(challenge, code.get()));
        PendingRegistration p = pending.findById(email).orElseThrow();
        p.attempts = 0; p.expiresAt = Instant.now().minusSeconds(1); pending.saveAndFlush(p);
        assertNotNull(registration.verify(challenge, code.get()));
        assertEquals(0, users.count());
    }

    @Test void resendHasCooldownAndInvalidatesOldCode() {
        String challenge = begin();
        String old = code.get();
        assertThrows(IllegalArgumentException.class, () -> registration.resend(challenge));
        PendingRegistration p = pending.findById(email).orElseThrow();
        p.sentAt = Instant.now().minusSeconds(61); pending.saveAndFlush(p);
        registration.resend(challenge);
        assertNotEquals(old, code.get());
        assertNotNull(registration.verify(challenge, old));
        assertNull(registration.verify(challenge, code.get()));
    }

    @Test void failedSendRollsBackPendingRegistration() {
        doThrow(new IllegalStateException("SMTP unavailable")).when(mail).send(anyString(), anyString());
        assertThrows(IllegalStateException.class, this::begin);
        assertEquals(0, pending.count()); assertEquals(0, users.count());
    }

    @Test void acceptsNormalProvidersAndCustomDomainsAndRejectsDisposableAndMalformed() {
        for (String domain : new String[]{"gmail.com", "outlook.com", "hotmail.com", "utp.edu.pe", "miempresa.com"}) {
            assertEquals("ana@" + domain, policy.normalize("Ana@" + domain));
        }
        for (String invalid : new String[]{"ana", "a@@gmail.com", "a@localhost", "a@mailinator.com", "a@sub.mailinator.com", "a@yopmail.com", "Name <a@gmail.com>"}) {
            assertThrows(IllegalArgumentException.class, () -> policy.normalize(invalid));
        }
    }

    @Test void webFlowRequiresSessionCodeAndCsrf() throws Exception {
        MockHttpSession session = new MockHttpSession();
        mvc.perform(get("/register").session(session)).andExpect(status().isOk());
        String csrf = (String) session.getAttribute("registrationCsrf");
        mvc.perform(post("/register").session(session).param("firstName", "Ana").param("lastName", "Pérez")
                .param("username", email).param("password", "Clave123!").param("repeatedPassword", "Clave123!"))
                .andExpect(redirectedUrl("/register"));
        verifyNoInteractions(mail);
        mvc.perform(post("/register").session(session).param("csrf", csrf).param("firstName", "Ana").param("lastName", "Pérez")
                .param("username", email).param("password", "Clave123!").param("repeatedPassword", "Clave123!"))
                .andExpect(redirectedUrl("/verify-email"));
        mvc.perform(get("/verify-email").session(session)).andExpect(status().isOk());
        mvc.perform(post("/verify-email").session(session).param("csrf", csrf).param("code", code.get()))
                .andExpect(redirectedUrl("/login"));
        assertTrue(users.findByEmail(email).isPresent());
    }
}
