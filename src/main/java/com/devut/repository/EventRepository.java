package com.devut.repository;

import com.devut.model.Event;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long> {
    List<Event> findByCategory(String category);
    Optional<Event> findBySourceAndExternalId(String source, String externalId);
}

