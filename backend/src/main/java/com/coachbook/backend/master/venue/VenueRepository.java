package com.coachbook.backend.master.venue;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface VenueRepository extends JpaRepository<Venue, Long> {

    // Taken after the coach lock, always in that order, so two bookings never wait on each other in a circle.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from Venue v where v.venueId = :venueId")
    Optional<Venue> lockById(@Param("venueId") Long venueId);
}
