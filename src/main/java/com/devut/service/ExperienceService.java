package com.devut.service;

import com.devut.model.Experience;
import com.devut.model.ExperienceImage;
import com.devut.model.User;
import com.devut.repository.ExperienceRepository;
import java.io.IOException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.data.domain.PageImpl;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;
import java.util.stream.Collectors;
import org.springframework.data.domain.*;

@Service
public class ExperienceService {
    public static final int MAX_PHOTOS_PER_EXPERIENCE = 10;

    private final ExperienceRepository experiences;
    private final MediaStorageService mediaStorage;

    public ExperienceService(ExperienceRepository experiences, MediaStorageService mediaStorage) {
        this.experiences = experiences;
        this.mediaStorage = mediaStorage;
    }

    public Page<Experience> findAll(Pageable pageable) {
    Page<Long> idsPage = experiences.findExperienceIds(pageable);

    if (idsPage.isEmpty()) {
        return new PageImpl<>(List.of(), pageable, idsPage.getTotalElements());
    }

    List<Experience> results =
            experiences.findWithImagesAndAuthorByIdIn(idsPage.getContent());

    Map<Long, Experience> byId = results.stream()
            .collect(Collectors.toMap(Experience::getId, e -> e));

    List<Experience> ordered = idsPage.getContent().stream()
            .map(byId::get)
            .filter(Objects::nonNull)
            .toList();

        return new PageImpl<>(ordered, pageable, idsPage.getTotalElements());
    }

    public List<Experience> findAll() {
        return experiences.findAllByOrderByCreatedAtDesc();
    }

    public List<Experience> findByUser(Long userId) {
        return experiences.findByAuthorUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public Experience create(User user, String content, List<MultipartFile> media) throws IOException {
        if (user == null || content == null || content.isBlank()) {
            throw new IllegalArgumentException("El contenido de la publicación es obligatorio.");
        }
        List<MultipartFile> photos = media == null
                ? List.of()
                : media.stream().filter(file -> file != null && !file.isEmpty()).toList();
        if (photos.size() > MAX_PHOTOS_PER_EXPERIENCE) {
            throw new IllegalArgumentException("Cada publicación puede incluir hasta 10 fotos.");
        }

        Experience experience = new Experience();
        experience.setAuthorUser(user);
        experience.setAuthor(user.getFirstName() + " " + user.getLastName());
        experience.setContent(content.trim());
        experience.setCreatedAt(LocalDateTime.now());

        List<MediaStorageService.StoredMedia> uploaded = new ArrayList<>();
        try {
            for (MultipartFile photo : photos) {
                uploaded.add(mediaStorage.store(photo));
            }
            for (int position = 0; position < uploaded.size(); position++) {
                MediaStorageService.StoredMedia stored = uploaded.get(position);
                ExperienceImage image = new ExperienceImage();
                image.setImageUrl(stored.url());
                image.setMediaType(stored.contentType());
                image.setStorageKey(stored.storageKey());
                image.setPosition(position);
                experience.addImage(image);
            }
            return experiences.save(experience);
        } catch (IOException | RuntimeException exception) {
            uploaded.forEach(mediaStorage::delete);
            throw exception;
        }
    }

    @Transactional
    public boolean delete(Long id, Long userId) {
        Experience experience = experiences.findById(id).orElse(null);
        if (experience == null || experience.getAuthorUser() == null
                || !experience.getAuthorUser().getId().equals(userId)) {
            return false;
        }
        for (ExperienceImage image : experience.getGalleryImages()) {
            mediaStorage.delete(new MediaStorageService.StoredMedia(
                    image.getImageUrl(), image.getMediaType(), image.getStorageKey()));
        }
        experiences.delete(experience);
        return true;
    }
}
