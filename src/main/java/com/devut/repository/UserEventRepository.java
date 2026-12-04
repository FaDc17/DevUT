package com.devut.repository;

import com.devut.model.UserEvent;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UserEventRepository extends JpaRepository<UserEvent, Long> {
    List<UserEvent> findByUserIdOrderBySavedAtDesc(Long userId);
    Optional<UserEvent> findByUserIdAndEventId(Long userId, Long eventId);
}
