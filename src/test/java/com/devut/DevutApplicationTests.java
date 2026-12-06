package com.devut;

import com.devut.Security.JwtService;
import com.devut.model.Event;
import com.devut.model.EventComment;
import com.devut.model.Experience;
import com.devut.model.ExperienceImage;
import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.EventCommentRepository;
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
