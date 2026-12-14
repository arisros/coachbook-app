package com.coachbook.backend.transaction.booking;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface BookingRepository extends JpaRepository<Booking, Long> {

    List<Booking> findByCoachCoachIdAndBookingDateAndStatusIn(
            Long coachId, LocalDate bookingDate, Collection<BookingStatus> statuses);

    List<Booking> findByVenueVenueIdAndBookingDateAndStatusIn(
            Long venueId, LocalDate bookingDate, Collection<BookingStatus> statuses);

    List<Booking> findByCustomerCustomerIdOrderByBookingDateDescStartTimeDesc(Long customerId);

    List<Booking> findByCoachCoachIdOrderByBookingDateDescStartTimeDesc(Long coachId);

    List<Booking> findByBookingDateOrderByStartTime(LocalDate bookingDate);

    long countByTrainingPackagePackageId(Long packageId);

    long countByCustomerCustomerId(Long customerId);
}
