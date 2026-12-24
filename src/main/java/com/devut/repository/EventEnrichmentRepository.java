package com.devut.repository;
 
import com.devut.model.EventEnrichment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
 
public interface EventEnrichmentRepository extends JpaRepository<EventEnrichment, Long> {
    Optional<EventEnrichment> findByEvent_Id(Long eventId);
    List<EventEnrichment> findByEvent_IdInAndStatus(
            List<Long> eventIds, EventEnrichment.Status status);
    List<EventEnrichment> findTop10ByStatusOrderByIdAsc(EventEnrichment.Status status);
}
