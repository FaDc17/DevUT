package com.devut.repository;

import com.devut.model.EventComment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;


public interface EventCommentRepository extends JpaRepository<EventComment, Long>{
    Page<EventComment> findByEventIdOrderByCreatedAtDesc(Long eventId, Pageable pageable);
    @Transactional
    long deleteByIdAndEventIdAndAuthorUserId(Long id, Long eventId, Long authorUserId);
}
