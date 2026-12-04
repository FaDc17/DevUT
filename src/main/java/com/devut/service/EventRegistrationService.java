package com.devut.service;

import com.devut.model.Event;
import com.devut.model.User;
import com.devut.model.UserEvent;
import com.devut.repository.EventRepository;
import com.devut.repository.UserEventRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class EventRegistrationService {
    private final UserEventRepository registrations;
    private final EventRepository events;

    public EventRegistrationService(UserEventRepository registrations, EventRepository events) {
        this.registrations = registrations;
        this.events = events;
    }

    public List<Event> findByUser(Long userId) {
        return registrations.findByUserIdOrderBySavedAtDesc(userId).stream()
                .map(UserEvent::getEvent)
                .toList();
    }

    @Transactional
    public boolean add(User user, Long eventId) {
        Event event = events.findById(eventId).orElse(null);
        if (user == null || event == null || registrations.findByUserIdAndEventId(user.getId(), eventId).isPresent()) {
            return event != null;
        }
        UserEvent registration = new UserEvent();
        registration.setUser(user);
        registration.setEvent(event);
        registration.setSavedAt(LocalDateTime.now());
        registrations.save(registration);
        return true;
    }

    @Transactional
    public boolean remove(Long userId, Long eventId) {
        return registrations.findByUserIdAndEventId(userId, eventId)
                .map(registration -> {
                    registrations.delete(registration);
                    return true;
                }).orElse(false);
    }

    public boolean isSaved(Long userId, Long eventId) {
        return registrations.findByUserIdAndEventId(userId, eventId).isPresent();
    }
}
