package com.devut.repository;

import com.devut.model.PendingRegistration;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.*;
import org.springframework.data.repository.query.Param;

public interface PendingRegistrationRepository extends JpaRepository<PendingRegistration, String> {
    @Modifying
    @Query("delete from PendingRegistration p where p.expiresAt < :cutoff")
    int removeExpiredBefore(@Param("cutoff") java.time.Instant cutoff);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PendingRegistration p where p.email = :email")
    Optional<PendingRegistration> lockEmail(@Param("email") String email);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from PendingRegistration p where p.challenge = :challenge")
    Optional<PendingRegistration> lockChallenge(@Param("challenge") String challenge);
}
