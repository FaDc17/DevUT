package com.devut;

import com.devut.service.MediaStorageService;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.mock.web.MockMultipartFile;

import static org.junit.jupiter.api.Assertions.*;

class MediaStorageServiceTests {
    @TempDir
    Path temporaryDirectory;

    @Test
    void storesPngAsFileAndReturnsUrlInsteadOfBase64() throws Exception {
        MediaStorageService storage = new MediaStorageService(
                temporaryDirectory.toString(), "", "", "");
        byte[] png = {(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A};
        MockMultipartFile file = new MockMultipartFile("media", "photo.png", "image/png", png);

        MediaStorageService.StoredMedia stored = storage.store(file);

        assertTrue(stored.url().startsWith("/uploads/experiences/"));
        assertFalse(stored.url().contains("base64"));
        assertTrue(Files.exists(temporaryDirectory.resolve(stored.storageKey())));
        storage.delete(stored);
        assertFalse(Files.exists(temporaryDirectory.resolve(stored.storageKey())));
    }

    @Test
    void rejectsUnsupportedMimeType() {
        MediaStorageService storage = new MediaStorageService(
                temporaryDirectory.toString(), "", "", "");
        MockMultipartFile file = new MockMultipartFile(
                "media", "photo.gif", "image/gif", new byte[] {1, 2, 3});

        IllegalArgumentException error = assertThrows(
                IllegalArgumentException.class, () -> storage.store(file));

        assertTrue(error.getMessage().contains("JPG"));
    }
}
