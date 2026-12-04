package com.devut.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

@Service
public class MediaStorageService {
    private static final long MAX_FILE_SIZE = 5L * 1024 * 1024;
    private final Path localRoot;
    private final Cloudinary cloudinary;

    public MediaStorageService(
            @Value("${app.media.upload-dir:uploads/experiences}") String uploadDir,
            @Value("${CLOUDINARY_CLOUD_NAME:}") String cloudName,
            @Value("${CLOUDINARY_API_KEY:}") String apiKey,
            @Value("${CLOUDINARY_API_SECRET:}") String apiSecret) {
        this.localRoot = Path.of(uploadDir).toAbsolutePath().normalize();
        this.cloudinary = cloudName.isBlank() || apiKey.isBlank() || apiSecret.isBlank()
                ? null
                : new Cloudinary(ObjectUtils.asMap(
                        "cloud_name", cloudName,
                        "api_key", apiKey,
                        "api_secret", apiSecret,
                        "secure", true));
    }

    public StoredMedia store(MultipartFile media) throws IOException {
        validate(media);
        String contentType = media.getContentType();

        if (cloudinary != null) {
            Map<?, ?> result = cloudinary.uploader().upload(media.getBytes(), ObjectUtils.asMap(
                    "folder", "devut/experiences",
                    "resource_type", "image",
                    "format", extensionFor(contentType)));
            return new StoredMedia(
                    String.valueOf(result.get("secure_url")),
                    contentType,
                    String.valueOf(result.get("public_id")));
        }

        Files.createDirectories(localRoot);
        String fileName = UUID.randomUUID() + "." + extensionFor(contentType);
        Path target = localRoot.resolve(fileName).normalize();
        if (!target.startsWith(localRoot)) {
            throw new IOException("Ruta de almacenamiento no válida.");
        }
        Files.copy(media.getInputStream(), target, StandardCopyOption.REPLACE_EXISTING);
        return new StoredMedia("/uploads/experiences/" + fileName, contentType, fileName);
    }

    public void delete(StoredMedia media) {
        if (media == null || media.storageKey() == null) return;
        try {
            if (cloudinary != null && media.storageKey().startsWith("devut/")) {
                cloudinary.uploader().destroy(media.storageKey(), ObjectUtils.asMap("resource_type", "image"));
            } else {
                Files.deleteIfExists(localRoot.resolve(media.storageKey()).normalize());
            }
        } catch (Exception ignored) {
            // La publicación ya puede eliminarse; el error queda aislado del request.
        }
    }

    public boolean isExternalStorageEnabled() {
        return cloudinary != null;
    }

    private void validate(MultipartFile media) throws IOException {
        if (media == null || media.isEmpty()) {
            throw new IllegalArgumentException("Selecciona una imagen antes de publicar.");
        }
        if (media.getSize() > MAX_FILE_SIZE) {
            throw new IllegalArgumentException("La imagen no puede superar los 5 MB.");
        }
        String contentType = media.getContentType();
        if (!isSupportedType(contentType)) {
            throw new IllegalArgumentException("Formato no soportado. Usa JPG, JPEG, PNG o WEBP.");
        }
        byte[] header = media.getBytes();
        if (!matchesSignature(contentType, header)) {
            throw new IllegalArgumentException("El contenido de la imagen no coincide con su tipo MIME.");
        }
    }

    private boolean isSupportedType(String contentType) {
        return "image/jpeg".equalsIgnoreCase(contentType)
                || "image/jpg".equalsIgnoreCase(contentType)
                || "image/png".equalsIgnoreCase(contentType)
                || "image/webp".equalsIgnoreCase(contentType);
    }

    private boolean matchesSignature(String contentType, byte[] bytes) {
        if ("image/png".equalsIgnoreCase(contentType)) {
            return bytes.length >= 8 && bytes[0] == (byte) 0x89 && bytes[1] == 0x50
                    && bytes[2] == 0x4E && bytes[3] == 0x47 && bytes[4] == 0x0D
                    && bytes[5] == 0x0A && bytes[6] == 0x1A && bytes[7] == 0x0A;
        }
        if ("image/webp".equalsIgnoreCase(contentType)) {
            return bytes.length >= 12 && bytes[0] == 'R' && bytes[1] == 'I'
                    && bytes[2] == 'F' && bytes[3] == 'F' && bytes[8] == 'W'
                    && bytes[9] == 'E' && bytes[10] == 'B' && bytes[11] == 'P';
        }
        return bytes.length >= 3 && bytes[0] == (byte) 0xFF
                && bytes[1] == (byte) 0xD8 && bytes[2] == (byte) 0xFF;
    }

    private String extensionFor(String contentType) {
        if ("image/png".equalsIgnoreCase(contentType)) return "png";
        if ("image/webp".equalsIgnoreCase(contentType)) return "webp";
        return "jpg";
    }

    public record StoredMedia(String url, String contentType, String storageKey) {}
}
