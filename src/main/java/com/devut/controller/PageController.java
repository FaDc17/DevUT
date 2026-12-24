package com.devut.controller;

import com.devut.dto.LoginResult;
import com.devut.model.Event;
import com.devut.model.EventComment;
import com.devut.model.EventEnrichment;
import com.devut.model.Experience;
import com.devut.model.ExperienceImage;
import com.devut.model.User;
import com.devut.model.UserRole;
import com.devut.repository.EventCommentRepository;
import com.devut.repository.EventEnrichmentRepository;
import com.devut.service.AuthService;
import com.devut.service.EventRegistrationService;
import com.devut.service.EventService;
import com.devut.service.ExperienceService;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.jsoup.Jsoup;
import jakarta.servlet.http.HttpSession;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import com.devut.service.EventCommentService;

@Controller
public class PageController {
    private static final Logger log = LoggerFactory.getLogger(PageController.class);
    private static final Pattern REGISTRATION_PROMPT = Pattern.compile(
            "(?iu)^(?:inscr[ií]bete|reg[ií]strate|register|sign up)\\b[^.!?]*[.!?]?\\s*");
    private static final int EVENT_SUMMARY_MAX_LENGTH = 200;
    private final EventService events;
    private final AuthService authService;
    private final ExperienceService experiences;
    private final EventRegistrationService registrations;
    private final EventCommentService eventCommentService;
    private final EventEnrichmentRepository enrichments;
    private final ObjectMapper objectMapper;

    public PageController(EventService events,
                          EventCommentService eventCommentService,
                          AuthService authService,
                          ExperienceService experiences,
                          EventRegistrationService registrations,
                          EventEnrichmentRepository enrichments,
                          ObjectMapper objectMapper) {
        this.events = events;
        this.authService = authService;
        this.experiences = experiences;
        this.registrations = registrations;
        this.eventCommentService = eventCommentService;
        this.enrichments = enrichments;
        this.objectMapper = objectMapper;
    }

    private void addEvents(Model model) {
        model.addAttribute("events", events.findAll());
    }

    private User currentUser(HttpSession session) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.isAuthenticated()
                && !(authentication instanceof AnonymousAuthenticationToken)) {
            return authService.findUserEntity(authentication.getName());
        }
        Object email = session.getAttribute("userEmail");
        return email == null ? null : authService.findUserEntity(email.toString());
    }

    private boolean isAdmin(HttpSession session) {
        User user = currentUser(session);
        return user != null && user.getRole() == UserRole.ADMIN;
    }

    private ResponseEntity<Map<String, String>> unauthorized() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("error", "Debes iniciar sesión para realizar esta acción."));
    }

    @GetMapping({"/", "/login"})
    public String login(@RequestParam(required = false) String error, Model model) {
        model.addAttribute("error", error);
        return "auth";
    }

    @PostMapping("/login")
    public String login(@RequestParam(required = false) String username,
                        @RequestParam(required = false) String password,
                        HttpSession session) {
        LoginResult result = authService.authenticate(username, password);
        if (!result.successful()) {
            return "redirect:/login?error=" + URLEncoder.encode(result.error(), StandardCharsets.UTF_8);
        }

        session.setAttribute("displayName", result.displayName());
        session.setAttribute("isAdmin", result.admin());
        session.setAttribute("userEmail", username == null ? null : username.trim().toLowerCase());
        return result.admin() ? "redirect:/admin" : "redirect:/home";
    }

    @GetMapping("/home")
    public String home(Model model) { addEvents(model); return "home"; }

    @GetMapping("/events")
    public String eventList(@RequestParam(defaultValue = "0") int page,
                            @RequestParam(required = false) String search,
                            @RequestParam(required = false) String category,
                            Model model) {
        int pageNumber = Math.max(0, page);
        String searchTerm = search == null || search.isBlank() ? null : search.trim();
        String selectedCategory = category == null || category.isBlank()
                || "Todas las categorías".equals(category) ? null : category;
        PageRequest pageRequest = PageRequest.of(
                pageNumber, 10, Sort.by(Sort.Direction.ASC, "id"));
        Page<Event> eventPage = events.search(searchTerm, selectedCategory, pageRequest);
        if (eventPage.getTotalPages() > 0 && pageNumber >= eventPage.getTotalPages()) {
            pageNumber = eventPage.getTotalPages() - 1;
            eventPage = events.search(searchTerm, selectedCategory, PageRequest.of(
                    pageNumber, 10, Sort.by(Sort.Direction.ASC, "id")));
        }
        List<Long> eventIds = eventPage.getContent().stream().map(Event::getId).toList();
        Map<Long, String> eventSummaries = new HashMap<>();
        if (!eventIds.isEmpty()) {
            for (EventEnrichment ficha : enrichments.findByEvent_IdInAndStatus(
                    eventIds, EventEnrichment.Status.GENERADA)) {
                Object summary = parseFichaBlocks(ficha).get("resumen");
                if (summary instanceof String text && !text.isBlank()) {
                    eventSummaries.put(ficha.getEventId(), text);
                }
            }
        }
        for (Event event : eventPage.getContent()) {
            if (!eventSummaries.containsKey(event.getId())) {
                String summary = shortEventSummary(event.getDescription());
                if (summary != null) eventSummaries.put(event.getId(), summary);
            }
        }
        model.addAttribute("events", eventPage.getContent());
        model.addAttribute("eventsPage", eventPage);
        model.addAttribute("eventSummaries", eventSummaries);
        model.addAttribute("searchTerm", search == null ? "" : search);
        model.addAttribute("selectedCategory", selectedCategory);
        return "events";
    }

    private String shortEventSummary(String description) {
        if (description == null || description.isBlank()) return null;
        String text = Jsoup.parseBodyFragment(description).text().replaceAll("\\s+", " ").trim();
        text = REGISTRATION_PROMPT.matcher(text).replaceFirst("").trim();
        if (text.isBlank()) return null;
        if (text.length() <= EVENT_SUMMARY_MAX_LENGTH) return text;

        int sentenceEnd = Math.max(
                text.lastIndexOf(". ", EVENT_SUMMARY_MAX_LENGTH),
                Math.max(text.lastIndexOf("! ", EVENT_SUMMARY_MAX_LENGTH),
                        text.lastIndexOf("? ", EVENT_SUMMARY_MAX_LENGTH)));
        if (sentenceEnd >= EVENT_SUMMARY_MAX_LENGTH / 2) {
            return text.substring(0, sentenceEnd + 1).trim();
        }
        int wordEnd = text.lastIndexOf(' ', EVENT_SUMMARY_MAX_LENGTH);
        if (wordEnd < EVENT_SUMMARY_MAX_LENGTH / 2) wordEnd = EVENT_SUMMARY_MAX_LENGTH;
        return text.substring(0, wordEnd).trim() + "…";
    }

    @GetMapping("/event/{id}")
    public String eventDetail(@PathVariable Long id,
                              @RequestParam(defaultValue = "0") int commentPage,
                              Model model,
                              HttpSession session) {
        Event event = events.findById(id);
        if (event == null) return "redirect:/events";
        model.addAttribute("event", event);
        EventEnrichment ficha = enrichments.findByEvent_Id(id).orElse(null);
        Map<String, Object> fichaBlocks = ficha != null
                && ficha.getStatus() == EventEnrichment.Status.GENERADA
                ? parseFichaBlocks(ficha)
                : Map.of();
        Object summary = fichaBlocks.get("resumen");
        boolean fichaGenerada = summary instanceof String text && !text.isBlank();
        model.addAttribute("fichaGenerada", fichaGenerada);
        model.addAttribute("fichaBlocks", fichaBlocks);
        model.addAttribute("fichaTipoEvento", fichaGenerada ? ficha.getEventType() : null);
        String organizerRegistrationUrl = event.getOrganizerRegistrationUrl();
        model.addAttribute("registrationUrl",
                organizerRegistrationUrl == null || organizerRegistrationUrl.isBlank()
                        ? event.getRegistrationUrl()
                        : organizerRegistrationUrl);
        User user = currentUser(session);
        Page<EventComment> commentsPage = eventCommentService.findByEventId(id, Math.max(0, commentPage), 10);
        model.addAttribute("comments", commentsPage.getContent());
        model.addAttribute("commentsPage", commentsPage);
        model.addAttribute("eventSaved", user != null && registrations.isSaved(user.getId(), id));
        model.addAttribute("currentUserId", user == null ? null : user.getId());
        return "event-detail";
    }

    private Map<String, Object> parseFichaBlocks(EventEnrichment ficha) {
        if (ficha.getBlocksJson() == null || ficha.getBlocksJson().isBlank()) {
            return Map.of();
        }
        try {
            Map<String, Object> rawBlocks = objectMapper.readValue(
                    ficha.getBlocksJson(), new TypeReference<>() {});
            if (rawBlocks == null) return Map.of();

            Map<String, Object> visibleBlocks = new HashMap<>();
            copyTextBlock(rawBlocks, visibleBlocks, "resumen");
            copyTextBlock(rawBlocks, visibleBlocks, "dirigidoA");
            copyTextBlock(rawBlocks, visibleBlocks, "porQueParticipar");
            copyListBlock(rawBlocks, visibleBlocks, "aprenderas");
            copyListBlock(rawBlocks, visibleBlocks, "tecnologias");
            copyListBlock(rawBlocks, visibleBlocks, "requisitos");
            copyListBlock(rawBlocks, visibleBlocks, "veSi");
            return visibleBlocks;
        } catch (JsonProcessingException e) {
            log.warn("La ficha guardada para el evento {} no contiene JSON válido", ficha.getEventId(), e);
            return Map.of();
        }
    }

    private void copyTextBlock(Map<String, Object> source,
                               Map<String, Object> target,
                               String name) {
        Object value = source.get(name);
        if (value instanceof String text && !text.isBlank()) target.put(name, text.trim());
    }

    private void copyListBlock(Map<String, Object> source,
                               Map<String, Object> target,
                               String name) {
        Object value = source.get(name);
        if (!(value instanceof List<?> items)) return;
        List<String> visibleItems = new ArrayList<>();
        for (Object item : items) {
            if (item instanceof String text && !text.isBlank()) visibleItems.add(text.trim());
        }
        if (!visibleItems.isEmpty()) target.put(name, visibleItems);
    }

    @GetMapping("/experiencias")
    public String experiences(Model model, HttpSession session) {
        Page<Experience> experiencePage =
        experiences.findAll(PageRequest.of(0, 10));
        model.addAttribute("experiences", experiencePage.getContent());
        model.addAttribute("experiencePage", experiencePage);
        User user = currentUser(session);
        model.addAttribute("currentUserId", user == null ? null : user.getId());
        return "experiences";
    }

    @GetMapping("/dashboard")
    public String dashboard(Model model, HttpSession session,
                            @RequestParam(required = false) String profileUpdated,
                            @RequestParam(required = false) String profileError) {
        addEvents(model);
        User user = currentUser(session);
        if (user == null) {
            model.addAttribute("displayName", session.getAttribute("displayName"));
            model.addAttribute("myExperiences", List.of());
            model.addAttribute("savedEvents", List.of());
            model.addAttribute("currentUserId", null);
            return "dashboard";
        }
        String displayName = user.getFirstName() + " " + user.getLastName();
        session.setAttribute("displayName", displayName);
        model.addAttribute("displayName", displayName);
        model.addAttribute("firstName", user.getFirstName());
        model.addAttribute("lastName", user.getLastName());
        model.addAttribute("userEmail", user.getEmail());
        model.addAttribute("myExperiences", experiences.findByUser(user.getId()));
        model.addAttribute("savedEvents", registrations.findByUser(user.getId()));
        model.addAttribute("currentUserId", user.getId());
        if ("true".equals(profileUpdated)) {
            model.addAttribute("profileMessage", "Tus datos se actualizaron correctamente.");
        }
        if ("true".equals(profileError)) {
            model.addAttribute("profileMessage", "No se pudieron guardar los cambios. Revisa los datos e inténtalo nuevamente.");
        }
        return "dashboard";
    }

    @PostMapping("/profile")
    public String updateProfile(@RequestParam String firstName,
                                @RequestParam String lastName,
                                @RequestParam String email,
                                HttpSession session,
                                RedirectAttributes redirectAttributes) {
        User user = currentUser(session);
        if (user != null && authService.updateProfile(user.getEmail(), firstName, lastName, email)) {
            if (session.getAttribute("userEmail") != null) {
                session.setAttribute("userEmail", email.trim().toLowerCase());
                session.setAttribute("displayName", firstName.trim() + " " + lastName.trim());
            }
            redirectAttributes.addAttribute("profileUpdated", "true");
        } else {
            redirectAttributes.addAttribute("profileError", "true");
        }
        return "redirect:/dashboard";
    }

    @PostMapping("/api/experiences")
    @ResponseBody
    public ResponseEntity<?> createExperience(@RequestParam String content,
                                              @RequestParam(required = false) List<MultipartFile> media,
                                              HttpSession session) {
        User user = currentUser(session);
        if (user == null) return unauthorized();
        try {
            Experience experience = experiences.create(user, content, media);
            List<Map<String, String>> gallery = experience.getGalleryImages().stream()
                    .map(image -> Map.of(
                            "imageUrl", image.getImageUrl(),
                            "mediaType", image.getMediaType() == null ? "" : image.getMediaType()))
                    .toList();
            Map<String, String> firstImage = gallery.isEmpty() ? Map.of() : gallery.get(0);
            return ResponseEntity.ok(Map.of(
                    "id", experience.getId(),
                    "author", experience.getAuthor(),
                    "content", experience.getContent(),
                    "images", gallery,
                    "imageUrl", firstImage.getOrDefault("imageUrl", ""),
                    "mediaType", firstImage.getOrDefault("mediaType", ""),
                    "createdAt", experience.getCreatedAt().toString()));
        } catch (IllegalArgumentException exception) {
            return ResponseEntity.badRequest().body(Map.of("error", exception.getMessage()));
        } catch (Exception exception) {
            log.error("Error al guardar la experiencia del usuario {}", user.getId(), exception);
            return ResponseEntity.internalServerError().body(Map.of(
                    "error", "No se pudo guardar la publicación. Revisa el formato y el tamaño de la imagen.",
                    "technicalDetail", exception.getMessage() == null ? exception.getClass().getSimpleName() : exception.getMessage()));
        }
    }

    @DeleteMapping("/api/experiences/{id}")
    @ResponseBody
    public ResponseEntity<?> deleteExperience(@PathVariable Long id, HttpSession session) {
        User user = currentUser(session);
        if (user == null) return unauthorized();
        if (!experiences.delete(id, user.getId())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "No puedes eliminar esta publicación."));
        }
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/events/{id}/registration")
    @ResponseBody
    public ResponseEntity<?> saveEvent(@PathVariable Long id, HttpSession session) {
        User user = currentUser(session);
        if (user == null) return unauthorized();
        return registrations.add(user, id)
                ? ResponseEntity.ok(Map.of("saved", true))
                : ResponseEntity.notFound().build();
    }

    @DeleteMapping("/api/events/{id}/registration")
    @ResponseBody
    public ResponseEntity<?> removeEvent(@PathVariable Long id, HttpSession session) {
        User user = currentUser(session);
        if (user == null) return unauthorized();
        registrations.remove(user.getId(), id);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/events/{id}/comments")
    @ResponseBody
    public ResponseEntity<?> addComment(@PathVariable Long id, @RequestParam String content,
                                        HttpSession session) {
        User user = currentUser(session);
        if (user == null) return unauthorized();
        if (events.findById(id) == null || content == null || content.isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "El comentario no puede estar vacío."));
        }
        EventComment comment = new EventComment();
        comment.setEventId(id);
        comment.setAuthorUser(user);
        comment.setAuthor(user.getFirstName() + " " + user.getLastName());
        comment.setContent(content.trim());
        comment.setCreatedAt(LocalDateTime.now());
        eventCommentService.save(comment);
        return ResponseEntity.ok(Map.of(
                "id", comment.getId(),
                "author", comment.getAuthor(),
                "content", comment.getContent(),
                "createdAt", "Ahora"));
    }

    @DeleteMapping("/api/events/{eventId}/comments/{commentId}")
    @ResponseBody
    public ResponseEntity<?> deleteComment(@PathVariable Long eventId, @PathVariable Long commentId,
                                            HttpSession session) {
        User user = currentUser(session);
        if (user == null) return unauthorized();
        if (events.findById(eventId) == null) return ResponseEntity.notFound().build();

        long deleted = eventCommentService.delete(commentId, eventId, user.getId());
        if (deleted == 0) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("error", "No puedes eliminar este comentario."));
        }
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/logout")
    public String logout(HttpSession session) {
        session.invalidate();
        return "redirect:/login";
    }

    @GetMapping("/admin")
    public String admin(Model model, HttpSession session) {
        if (!isAdmin(session)) return "redirect:/login";
        addEvents(model);
        return "admin";
    }

    @PostMapping("/admin/events")
    public String addEvent(HttpSession session) {
        if (!isAdmin(session)) return "redirect:/login";
        return "redirect:/admin?tab=list";
    }
}
