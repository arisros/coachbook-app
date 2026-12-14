package com.coachbook.backend.transaction.payment;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentEventRepository extends JpaRepository<PaymentEvent, Long> {

    Optional<PaymentEvent> findByEventId(String eventId);

    List<PaymentEvent> findByPaymentPaymentIdOrderByIdDesc(Long paymentId);

    @Modifying
    @Query("delete from PaymentEvent e where e.payment.paymentId in "
            + "(select p.paymentId from Payment p where p.booking.bookingId = :bookingId)")
    void deleteAllForBooking(@Param("bookingId") Long bookingId);
}
