package com.devut.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import com.devut.model.Experience;
import com.devut.model.User;
import com.devut.service.AuthService;
import com.devut.service.ExperienceService;

import java.util.*;

import jakarta.servlet.http.HttpSession;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/api/experiences")
public class ExperienceController {

    private final ExperienceService experienceService;
    private final AuthService authService;

    public ExperienceController(ExperienceService experienceService, AuthService authService) {
        this.experienceService = experienceService;
        this.authService = authService;
    }

    @GetMapping
    @ResponseBody
    public ResponseEntity<?> getExperiences(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            HttpSession session) {

        if (page < 0 || size < 1 || size > 30) {
            return ResponseEntity.badRequest()
                    .body(Map.of("error", "Parámetros de paginación inválidos"));
        }

        Page<Experience> experiencesPage = experienceService.findAll(
                PageRequest.of(page, size));
        User user = currentUser(session);
        Long currentUserId = user == null ? null : user.getId();

        return ResponseEntity.ok(Map.of(
                "content", experiencesPage.getContent().stream()
                        .map(experience -> toResponse(experience, currentUserId))
                        .toList(),
                "currentPage", page,
                "totalPages", experiencesPage.getTotalPages(),
                "totalElements", experiencesPage.getTotalElements(),
                "hasNext", experiencesPage.hasNext()
        ));
    }

    private User currentUser(HttpSession session) {
        Object email = session.getAttribute("userEmail");
        return email == null ? null : authService.findUserEntity(email.toString());
    }

    private Map<String, Object> toResponse(Experience experience, Long currentUserId) {
        List<Map<String, String>> images = experience.getGalleryImages()
                .stream()
                .map(image -> Map.of(
                        "imageUrl", image.getImageUrl(),
                        "mediaType", image.getMediaType() == null
                                ? "" : image.getMediaType()
                ))
                .toList();

        return Map.of(
                "id", experience.getId(),
                "author", experience.getAuthorDisplayName(),
                "content", experience.getContent() == null
                        ? "" : experience.getContent(),
                "images", images,
                "createdAt", experience.getCreatedAt().toString(),
                "canDelete", experience.getAuthorUser() != null
                        && experience.getAuthorUser().getId().equals(currentUserId)
        );
    }
}

