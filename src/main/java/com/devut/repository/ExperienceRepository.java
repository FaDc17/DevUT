package com.devut.repository;

import com.devut.model.Experience;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ExperienceRepository extends JpaRepository<Experience, Long> {
    @EntityGraph(attributePaths = {"images", "authorUser"})
    List<Experience> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"images", "authorUser"})
    List<Experience> findByAuthorUserIdOrderByCreatedAtDesc(Long userId);

    @Override
    @EntityGraph(attributePaths = "images")
    Optional<Experience> findById(Long id);
}
