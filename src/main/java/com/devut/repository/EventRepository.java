package com.devut.repository;

import com.devut.model.Event;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByCategory(String category);
    Optional<Event> findBySourceAndExternalId(String source, String externalId);
    Page<Event> findAllByOrderByIdAsc(Pageable pageable);
    Page<Event> findByTitleContainingIgnoreCaseOrderByIdAsc(String title, Pageable pageable);
    Page<Event> findByCategoryOrderByIdAsc(String category, Pageable pageable);
    Page<Event> findByTitleContainingIgnoreCaseAndCategoryOrderByIdAsc(
            String title, String category, Pageable pageable);
}

