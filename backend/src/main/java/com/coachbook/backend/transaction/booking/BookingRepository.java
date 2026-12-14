package com.coachbook.backend.transaction.booking;

import jakarta.persistence.LockModeType;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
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

    // Status changes (payment result, cancel, expiry) lock the booking so two of them cannot overwrite each other.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select b from Booking b where b.bookingId = :bookingId")
    Optional<Booking> lockById(@Param("bookingId") Long bookingId);

    // Unpaid bookings with no payment the customer can still use: nothing PENDING and every deadline passed.
    @Query(
            "select b from Booking b where b.status = com.coachbook.backend.transaction.booking.BookingStatus.PENDING_PAYMENT"
                    + " and not exists (select p from Payment p where p.booking = b and"
                    + " (p.status = com.coachbook.backend.transaction.payment.PaymentStatus.PENDING or p.expiresAt > :now))")
    List<Booking> findUnpaidPastDeadline(@Param("now") LocalDateTime now);
}
