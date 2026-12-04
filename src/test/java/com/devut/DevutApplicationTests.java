package com.devut;

import com.devut.model.Experience;
import com.devut.model.ExperienceImage;
import com.devut.model.User;
import com.devut.repository.ExperienceRepository;
import com.devut.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.stream.IntStream;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class DevutApplicationTests {
    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ExperienceRepository experiences;

    @Autowired
    private UserRepository users;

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
}
