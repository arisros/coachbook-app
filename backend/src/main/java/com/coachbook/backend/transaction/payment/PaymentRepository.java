package com.coachbook.backend.transaction.payment;

import jakarta.persistence.LockModeType;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, Long> {

    List<Payment> findAllByOrderByPaymentIdDesc();

    List<Payment> findByStatusOrderByPaymentIdDesc(PaymentStatus status);

    List<Payment> findByBookingCustomerCustomerIdOrderByPaymentIdDesc(Long customerId);

    List<Payment> findByBookingBookingIdOrderByPaymentIdDesc(Long bookingId);

    List<Payment> findByStatusAndExpiresAtBefore(PaymentStatus status, LocalDateTime time);

    boolean existsByBookingBookingIdAndStatusIn(Long bookingId, List<PaymentStatus> statuses);

    long countByBookingBookingId(Long bookingId);

    Optional<Payment> findByProviderRef(String providerRef);

    void deleteByBookingBookingId(Long bookingId);

    // SELECT ... FOR UPDATE: two results for the same payment (webhook, listener retry, status check) run one by one.
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.providerRef = :providerRef")
    Optional<Payment> lockByProviderRef(@Param("providerRef") String providerRef);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.paymentId = :paymentId")
    Optional<Payment> lockById(@Param("paymentId") Long paymentId);
}
