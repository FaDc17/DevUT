package com.devut.repository;

import com.devut.model.Experience;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ExperienceRepository extends JpaRepository<Experience, Long> {
    @EntityGraph(attributePaths = {"images", "authorUser"})
    List<Experience> findAllByOrderByCreatedAtDesc();

    @EntityGraph(attributePaths = {"images", "authorUser"})
    List<Experience> findByAuthorUserIdOrderByCreatedAtDesc(Long userId);

    @Override
    @EntityGraph(attributePaths = "images")
    Optional<Experience> findById(Long id);

    //PostgreSQL selecciona únicamente los IDs de las 10 experiencias correspondientes.
    //Recuperamos las imágenes y los autores solamente de esas 10 experiencias.

    @Query("SELECT e.id FROM Experience e ORDER BY e.createdAt DESC, e.id DESC")
    Page<Long> findExperienceIds(Pageable pageable);

    @EntityGraph(attributePaths = {"images", "authorUser"})
    @Query("SELECT DISTINCT e FROM Experience e WHERE e.id IN :ids")
    List<Experience> findWithImagesAndAuthorByIdIn(@Param("ids") List<Long> ids);
}
