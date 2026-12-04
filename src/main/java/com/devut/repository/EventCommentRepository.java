package com.devut.repository;

import com.devut.model.EventComment;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

public interface EventCommentRepository extends JpaRepository<EventComment, Long> {
    List<EventComment> findByEventIdOrderByCreatedAtDesc(Long eventId);
    @Transactional
    long deleteByIdAndEventIdAndAuthorUserId(Long id, Long eventId, Long authorUserId);
}
