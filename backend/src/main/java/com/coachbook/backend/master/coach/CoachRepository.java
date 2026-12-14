package com.coachbook.backend.master.coach;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface CoachRepository extends JpaRepository<Coach, Long> {

    Optional<Coach> findByEmailIgnoreCase(String email);

    // SELECT ... FOR UPDATE: two bookings for the same coach wait for each other instead of both passing the clash
    // check.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Coach c where c.coachId = :coachId")
    Optional<Coach> lockById(@Param("coachId") Long coachId);
}
