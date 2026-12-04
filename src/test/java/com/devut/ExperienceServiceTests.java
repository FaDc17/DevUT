package com.devut;

import com.devut.model.Experience;
import com.devut.model.User;
import com.devut.repository.ExperienceRepository;
import com.devut.service.ExperienceService;
import com.devut.service.MediaStorageService;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class ExperienceServiceTests {
    private final ExperienceRepository experiences = mock(ExperienceRepository.class);
    private final MediaStorageService mediaStorage = mock(MediaStorageService.class);
    private final ExperienceService service = new ExperienceService(experiences, mediaStorage);

    @Test
    void storesImagesInTheirSelectedOrder() throws Exception {
        User user = new User();
        user.setFirstName("Ada");
        user.setLastName("Lovelace");
        MockMultipartFile first = photo("first.png");
        MockMultipartFile second = photo("second.png");
        when(mediaStorage.store(first)).thenReturn(new MediaStorageService.StoredMedia(
                "https://images.test/first.png", "image/png", "first"));
        when(mediaStorage.store(second)).thenReturn(new MediaStorageService.StoredMedia(
                "https://images.test/second.png", "image/png", "second"));
        when(experiences.save(any(Experience.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Experience result = service.create(user, "A gallery", List.of(first, second));

        assertEquals(2, result.getGalleryImages().size());
        assertEquals("https://images.test/first.png", result.getGalleryImages().get(0).getImageUrl());
        assertEquals("https://images.test/second.png", result.getGalleryImages().get(1).getImageUrl());
        assertEquals(List.of(0, 1), result.getGalleryImages().stream()
                .map(image -> image.getPosition()).toList());
    }

    @Test
    void rejectsMoreThanTenPhotosBeforeUploading() {
        User user = new User();
        user.setFirstName("Ada");
        user.setLastName("Lovelace");
        List<MultipartFile> photos = new ArrayList<>();
        for (int i = 0; i < 11; i++) photos.add(photo("photo-" + i + ".png"));

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () -> service.create(user, "Too many", new ArrayList<>(photos)));

        assertEquals("Cada publicación puede incluir hasta 10 fotos.", error.getMessage());
        verifyNoInteractions(mediaStorage, experiences);
    }

    private MockMultipartFile photo(String name) {
        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        return new MockMultipartFile("media", name, "image/png", png);
    }
}
