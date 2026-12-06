package com.devut.service;

import com.devut.model.EventComment;
import com.devut.repository.EventCommentRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

@Service
public class EventCommentService {
    private final EventCommentRepository repository;

    public EventCommentService(EventCommentRepository repository) {
        this.repository = repository;
    }

    public Page<EventComment> findByEventId(Long eventId, int page, int size) {
        return repository.findByEventIdOrderByCreatedAtDesc(
            eventId,
            PageRequest.of(page, size)
        );
    }

    public EventComment save(EventComment comment) {
        return repository.save(comment);
    }

    public long delete(Long commentId, Long eventId, Long userId) {
        return repository.deleteByIdAndEventIdAndAuthorUserId(
            commentId,
            eventId,
            userId
        );
    }

}
