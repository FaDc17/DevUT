package com.devut.model;

import java.time.OffsetDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "events")
public class Event {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(name = "titulo")
    private String title;
    @Column(name = "categoria")
    private String category;
    @Column(name = "fecha")
    private String date;
    @Column(name = "hora")
    private String time;
    @Column(name = "lugar")
    private String place;
    @Column(name = "organizador", length = 255)
    private String organizer;
    @Column(name = "descripcion", columnDefinition = "TEXT")
    private String description;
    @Column(name = "detalle_fuente", columnDefinition = "TEXT")
    private String sourceDetail;
    @Column(name = "acento")
    private String accent;
    @Column(name = "url_imagen")
    private String imageUrl;
    @Column(name = "url_registro", length = 500)
    private String registrationUrl;
    @Column(name = "url_registro_organizador", columnDefinition = "TEXT")
    private String organizerRegistrationUrl;
    @Column(name = "fuente", length = 20)
    private String source;
    @Column(name = "id_externo")
    private String externalId;
    @Column(name = "inicio")
    private OffsetDateTime startsAt;

    public Long getId() { 
        return id; 
    }
    public void setId(Long id) { 
        this.id = id; 
    }
    public String getTitle() { 
        return title; 
    }
    public void setTitle(String title) { 
        this.title = title; 
    }
    public String getCategory() { 
        return category; 
    }
    public void setCategory(String category) { 
        this.category = category; 
    }
    public String getDate() { 
        return date; 
    }

    public void setDate(String date) { 
        this.date = date; 
    }
    public String getTime() { 
        return time; 
    }
    public void setTime(String time) { 
        this.time = time; 
    }
    public String getPlace() { 
        return place; 
    }
    public void setPlace(String place) { 
        this.place = place; 
    }
    public String getOrganizer() {
        return organizer;
    }

    public void setOrganizer(String organizer) {
        this.organizer = organizer;
    }

    public String getDescription() { 
        return description; 
    }

    public void setDescription(String description) { 
        this.description = description; 
    }

    public String getSourceDetail() {
        return sourceDetail;
    }

    public void setSourceDetail(String sourceDetail) {
        this.sourceDetail = sourceDetail;
    }

    public String getAccent() { 
        return accent; 
    }

    public void setAccent(String accent) { 
        this.accent = accent; 
    }

    public String getImageUrl() { 
        return imageUrl; 
    }
    
    public void setImageUrl(String imageUrl) { 
        this.imageUrl = imageUrl; 
    }

    public String getRegistrationUrl() {
        return registrationUrl;
    }

    public void setRegistrationUrl(String registrationUrl) {
        this.registrationUrl = registrationUrl;
    }

    public String getOrganizerRegistrationUrl() {
        return organizerRegistrationUrl;
    }

    public void setOrganizerRegistrationUrl(String organizerRegistrationUrl) {
        this.organizerRegistrationUrl = organizerRegistrationUrl;
    }

    public String getSource() {
        return source;
    }

    public void setSource(String source) {
        this.source = source;
    }

    public String getExternalId() {
        return externalId;
    }

    public void setExternalId(String externalId) {
        this.externalId = externalId;
    }

    public OffsetDateTime getStartsAt() {
        return startsAt;
    }

    public void setStartsAt(OffsetDateTime startsAt) {
        this.startsAt = startsAt;
    }
}
