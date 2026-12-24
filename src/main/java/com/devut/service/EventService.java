package com.devut.service;

import com.devut.model.Event;
import com.devut.repository.EventRepository;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

@Service
public class EventService {
    private final EventRepository repository;

    public EventService(EventRepository repository) {
        this.repository = repository;
    }

    public List<Event> findAll() { return repository.findAll(); }

    public Page<Event> search(String title, String category, Pageable pageable) {
        if (title == null && category == null) {
            return repository.findAllByOrderByIdAsc(pageable);
        }
        if (title == null) {
            return repository.findByCategoryOrderByIdAsc(category, pageable);
        }
        if (category == null) {
            return repository.findByTitleContainingIgnoreCaseOrderByIdAsc(title, pageable);
        }
        return repository.findByTitleContainingIgnoreCaseAndCategoryOrderByIdAsc(
                title, category, pageable);
    }

    public Event findById(Long id) {
        return repository.findById(id).orElse(null);
    }
}
