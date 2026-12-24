package com.devut;

import com.devut.Security.JwtService;
import com.devut.model.Event;
import com.devut.model.EventComment;
import com.devut.model.EventEnrichment;
import com.devut.model.Experience;
import com.devut.model.ExperienceImage;
import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.EventCommentRepository;
import com.devut.repository.EventEnrichmentRepository;
import com.devut.repository.EventRepository;
import com.devut.repository.ExperienceRepository;
import com.devut.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:devut_test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1;DATABASE_TO_LOWER=TRUE",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.flyway.enabled=false",
        "app.jwt.secret=devut-test-secret-key-that-is-at-least-32-bytes",
        "app.admin.first-name=",
        "app.admin.last-name=",
        "app.admin.email=",
        "app.admin.initial-password="
})
class DevutApplicationTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ExperienceRepository experiences;

    @Autowired
    private EventRepository events;

    @Autowired
    private EventEnrichmentRepository enrichments;

    @Autowired
    private EventCommentRepository comments;

    @Autowired
    private UserRepository users;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Test
    void contextLoads() {
    }

    @Test
    void doesNotInsertShowcaseEventsOnStartup() {
        assertTrue(events.findAll().stream().noneMatch(event ->
                "Data & AI Lima Meetup".equals(event.getTitle())
                        || "Cloud Native Lima".equals(event.getTitle())
                        || "Software Architecture Night".equals(event.getTitle())
                        || "Startup Talks Lima".equals(event.getTitle())));
    }

    @Test
    void rendersGalleryAndMoreButtonForExperiencesWithOverFiveImages() throws Exception {
        User user = new User();
        user.setFirstName("Gallery");
        user.setLastName("Tester");
        user.setEmail("gallery-" + System.nanoTime() + "@example.test");
        user.setPassword("not-a-real-password");
        user = users.saveAndFlush(user);

        Experience experience = new Experience();
        experience.setAuthorUser(user);
        experience.setAuthor("Gallery Tester");
        experience.setContent("Gallery render test");
        experience.setCreatedAt(LocalDateTime.now());
        IntStream.range(0, 6).forEach(index -> {
            ExperienceImage image = new ExperienceImage();
            image.setImageUrl("https://images.test/photo-" + index + ".png");
            image.setMediaType("image/png");
            image.setStorageKey("photo-" + index);
            image.setPosition(index);
            experience.addImage(image);
        });
        experiences.saveAndFlush(experience);

        mockMvc.perform(get("/experiencias"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("experience-gallery-grid")))
                .andExpect(content().string(containsString("Ver más (+1)")))
                .andExpect(content().string(containsString("experience-gallery-photo-hidden")));
    }

    @Test
    void rendersCommentPaginationAndRequestedPage() throws Exception {
        Event event = new Event();
        event.setTitle("Pagination test");
        event = events.saveAndFlush(event);

        for (int index = 0; index < 11; index++) {
            EventComment comment = new EventComment();
            comment.setEventId(event.getId());
            comment.setAuthor("Tester");
            comment.setContent("Comentario de prueba " + index);
            comment.setCreatedAt(LocalDateTime.now().plusSeconds(index));
            comments.save(comment);
        }

        mockMvc.perform(get("/event/{id}", event.getId()).param("commentPage", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Página 2 de 2")))
                .andExpect(content().string(containsString("Comentario de prueba 0")))
                .andExpect(content().string(containsString("commentPage=0")));
    }

    @Test
    void rendersEventsInPagesOfTenWithNumberedNavigation() throws Exception {
        for (int index = 0; index < 11; index++) {
            Event event = new Event();
            event.setTitle("Event pagination test " + index);
            events.save(event);
        }
        long totalEvents = events.count();
        int expectedSecondPageSize = (int) Math.min(10, totalEvents - 10);

        MvcResult firstPage = mockMvc.perform(get("/events"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("class=\"event-pagination\"")))
                .andExpect(content().string(containsString("page=1")))
                .andReturn();
        assertEquals(10, org.springframework.util.StringUtils.countOccurrencesOf(
                firstPage.getResponse().getContentAsString(), "class=\"event-card event-horizontal\""));

        MvcResult secondPage = mockMvc.perform(get("/events").param("page", "1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("is-current")))
                .andReturn();
        assertEquals(expectedSecondPageSize, org.springframework.util.StringUtils.countOccurrencesOf(
                secondPage.getResponse().getContentAsString(), "class=\"event-card event-horizontal\""));

        mockMvc.perform(get("/events").param("search", "Event pagination test 0"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("<span>1</span> eventos")))
                .andExpect(content().string(containsString("Event pagination test 0")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("Event pagination test 1"))));
    }

    @Test
    void rendersExistingFichaSummaryInEventCardsWithoutShowingLongLumaDescription() throws Exception {
        Event event = new Event();
        event.setTitle("Concise preview test");
        event.setDescription("Inscríbete para obtener la dirección exacta. Texto largo que no debe mostrarse.");
        event.setDate("Vie, 26 de diciembre");
        event.setTime("7:00 p. m.");
        event.setPlace("Lima, Perú");
        event = events.saveAndFlush(event);

        EventEnrichment ficha = new EventEnrichment();
        ficha.setEvent(event);
        ficha.setStatus(EventEnrichment.Status.GENERADA);
        ficha.setContentHash("b".repeat(64));
        ficha.setBlocksJson("""
                {"resumen":"Encuentro breve sobre desarrollo de software y proyectos colaborativos."}
                """);
        enrichments.saveAndFlush(ficha);

        mockMvc.perform(get("/events").param("search", "Concise preview test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Encuentro breve sobre desarrollo de software y proyectos colaborativos.")))
                .andExpect(content().string(containsString("Vie, 26 de diciembre")))
                .andExpect(content().string(containsString("7:00 p. m.")))
                .andExpect(content().string(containsString("Lima, Perú")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("Inscríbete para obtener"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("Texto largo que no debe mostrarse."))));
    }

    @Test
    void cleansAndShortensEventDescriptionWhenNoFichaExists() throws Exception {
        String longDescription = "Inscríbete para obtener la dirección exacta. "
                + "Este encuentro presenta contenido útil para estudiantes. "
                + "Más detalles del evento. ".repeat(20);
        Event event = new Event();
        event.setTitle("Fallback preview test");
        event.setDescription(longDescription);
        events.saveAndFlush(event);

        mockMvc.perform(get("/events").param("search", "Fallback preview test"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(
                        "Este encuentro presenta contenido útil para estudiantes.")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString("Inscríbete para obtener"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        containsString(longDescription))));
    }

    @Test
    void rendersEventDateTimeAndRegistrationUrlFromEvent() throws Exception {
        Event event = new Event();
        event.setTitle("External registration test");
        event.setDescription("Descripción original para mostrar sin ficha.");
        event.setDate("Mar, 29 de diciembre");
        event.setTime("7:00 p. m.");
        event.setRegistrationUrl("https://luma.com/registro-test");
        event = events.saveAndFlush(event);

        mockMvc.perform(get("/event/{id}", event.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Mar, 29 de diciembre")))
                .andExpect(content().string(containsString("7:00 p. m.")))
                .andExpect(content().string(containsString("Descripción original para mostrar sin ficha.")))
                .andExpect(content().string(containsString("href=\"https://luma.com/registro-test\"")))
                .andExpect(content().string(containsString("target=\"_blank\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Jueves,"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("9:30 p. m."))));
    }

    @Test
    void rendersGeneratedEditorialFichaAndPrefersOrganizerRegistrationLink() throws Exception {
        Event event = new Event();
        event.setTitle("Spring Meetup");
        event.setDescription("Descripción original que no debe reemplazar la ficha.");
        event.setSourceDetail("Texto privado de la fuente que nunca debe mostrarse.");
        event.setRegistrationUrl("https://luma.com/evento");
        event.setOrganizerRegistrationUrl("https://eventos.example.org/registro");
        event.setAccent("#31a879");
        event = events.saveAndFlush(event);

        EventEnrichment ficha = new EventEnrichment();
        ficha.setEvent(event);
        ficha.setStatus(EventEnrichment.Status.GENERADA);
        ficha.setEventType("Taller");
        ficha.setContentHash("a".repeat(64));
        ficha.setBlocksJson("""
                {
                  "resumen": "Aprende Spring con un proyecto práctico.",
                  "aprenderas": ["Crear servicios REST"],
                  "dirigidoA": "Estudiantes con bases de Java",
                  "tecnologias": ["Java", "Spring Boot"],
                  "requisitos": [" ", ""],
                  "veSi": ["Quieres practicar backend"],
                  "porQueParticipar": "Terminarás con experiencia práctica."
                }
                """);
        enrichments.saveAndFlush(ficha);

        mockMvc.perform(get("/event/{id}", event.getId()))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Aprende Spring con un proyecto práctico.")))
                .andExpect(content().string(containsString("Crear servicios REST")))
                .andExpect(content().string(containsString("Estudiantes con bases de Java")))
                .andExpect(content().string(containsString("Spring Boot")))
                .andExpect(content().string(containsString("Terminarás con experiencia práctica.")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Requisitos"))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Descripción original que no debe reemplazar la ficha."))))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("Texto privado de la fuente"))))
                .andExpect(content().string(containsString("href=\"https://eventos.example.org/registro\"")))
                .andExpect(content().string(org.hamcrest.Matchers.not(containsString("href=\"https://luma.com/evento\""))))
                .andExpect(content().string(containsString("mobile-register-button")));
    }

    @Test
    void jwtLoginAuthenticatesAndLoadsDashboardWithoutSession() throws Exception {
        User user = createUser("jwt-user-" + System.nanoTime() + "@example.test", UserRole.USER);

        MvcResult login = mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + user.getEmail() + "\",\"password\":\"ValidPass123!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.rol").value("USER"))
                .andReturn();
        String token = objectMapper.readTree(login.getResponse().getContentAsString())
                .path("token").asText();

        mockMvc.perform(get("/dashboard").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString(user.getEmail())));
    }

    @Test
    void normalUserCannotAccessAdminWithForgedSessionFlag() throws Exception {
        User user = createUser("regular-user-" + System.nanoTime() + "@example.test", UserRole.USER);
        MockHttpSession session = new MockHttpSession();
        session.setAttribute("userEmail", user.getEmail());
        session.setAttribute("isAdmin", true);

        mockMvc.perform(get("/admin").session(session))
                .andExpect(status().isForbidden());
    }

    @Test
    void jwtIsRejectedAfterUserRoleChanges() throws Exception {
        User user = createUser("admin-user-" + System.nanoTime() + "@example.test", UserRole.ADMIN);
        String token = jwtService.generar(user);
        user.setRole(UserRole.USER);
        users.saveAndFlush(user);

        mockMvc.perform(get("/admin").header("Authorization", "Bearer " + token))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void jwtLoginRejectsInvalidEmailAndWrongPassword() throws Exception {
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"not-an-email\",\"password\":\"ValidPass123!\"}"))
                .andExpect(status().isBadRequest());

        User user = createUser("wrong-password-" + System.nanoTime() + "@example.test", UserRole.USER);
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"correo\":\"" + user.getEmail() + "\",\"password\":\"WrongPass123!\"}"))
                .andExpect(status().isUnauthorized());
    }

    private User createUser(String email, UserRole role) {
        User user = new User();
        user.setFirstName("Test");
        user.setLastName("User");
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode("ValidPass123!"));
        user.setRole(role);
        return users.saveAndFlush(user);
    }
}
