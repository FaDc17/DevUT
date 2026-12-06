package com.devut.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.CascadeType;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "experiences")
public class Experience {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
     @Column(name = "autor")
     private String author;
     @Column(name = "contenido", length = 4000)
     private String content;
     @Column(name = "url_imagen", columnDefinition = "TEXT")
     private String imageUrl;
     @Column(name = "tipo_media")
     private String mediaType;
     @Column(name = "clave_almacenamiento")
     private String storageKey;
     @Column(name = "creado_en")
     private LocalDateTime createdAt;
     @ManyToOne(fetch = FetchType.LAZY)
     @JoinColumn(name = "usuario_id")
    private User authorUser;
    @OneToMany(mappedBy = "experience", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("position ASC")
    private List<ExperienceImage> images = new ArrayList<>();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getAuthor() { return author; }
    public void setAuthor(String author) { this.author = author; }
    public String getContent() { return content; }
    public void setContent(String content) { this.content = content; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getMediaType() { return mediaType; }
    public void setMediaType(String mediaType) { this.mediaType = mediaType; }
    public String getStorageKey() { return storageKey; }
    public void setStorageKey(String storageKey) { this.storageKey = storageKey; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public User getAuthorUser() { return authorUser; }
    public void setAuthorUser(User authorUser) { this.authorUser = authorUser; }
    public List<ExperienceImage> getImages() { return images; }
    public List<ExperienceImage> getGalleryImages() {
        if (!images.isEmpty()) return images;
        if (imageUrl == null || imageUrl.isBlank()
                || (mediaType != null && mediaType.startsWith("video/"))) {
            return List.of();
        }
        ExperienceImage legacyImage = new ExperienceImage();
        legacyImage.setImageUrl(imageUrl);
        legacyImage.setMediaType(mediaType);
        legacyImage.setStorageKey(storageKey);
        return List.of(legacyImage);
    }
    public void addImage(ExperienceImage image) {
        image.setExperience(this);
        images.add(image);
    }
    public String getAuthorDisplayName() {
        return authorUser == null ? author : authorUser.getFirstName() + " " + authorUser.getLastName();
    }
}
