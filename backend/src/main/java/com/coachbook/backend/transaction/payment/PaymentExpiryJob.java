package com.coachbook.backend.transaction.payment;

import com.coachbook.backend.notification.BookingEvent;
import com.coachbook.backend.transaction.booking.Booking;
import com.coachbook.backend.transaction.booking.BookingRepository;
import com.coachbook.backend.transaction.booking.BookingStatus;
import java.time.Clock;
import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

// For when the webhook never comes: unpaid payments and bookings past their deadline free the slot again.
@Component
public class PaymentExpiryJob {

    public record Result(int payments, int bookings) {}

    private static final Logger log = LoggerFactory.getLogger(PaymentExpiryJob.class);

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private Clock clock;

    @Scheduled(
            fixedDelayString = "${coachbook.payment.expiry-check:PT1M}",
            initialDelayString = "${coachbook.payment.expiry-check:PT1M}")
    public void run() {
        Result result = expireOverdue();
        if (result.payments() > 0 || result.bookings() > 0) {
            log.info("expired {} payments and {} bookings", result.payments(), result.bookings());
        }
    }

    // One small transaction per row, each re-checking under the row lock: a payment result may have arrived meanwhile.
    public Result expireOverdue() {
        LocalDateTime now = LocalDateTime.now(clock);
        int payments = 0;
        for (Payment candidate : paymentRepository.findByStatusAndExpiresAtBefore(PaymentStatus.PENDING, now)) {
            Boolean expired = transaction.execute(status -> {
                Payment payment =
                        paymentRepository.lockById(candidate.getPaymentId()).orElseThrow();
                if (payment.getStatus() != PaymentStatus.PENDING
                        || payment.getExpiresAt().isAfter(now)) {
                    return false;
                }
                payment.setStatus(PaymentStatus.EXPIRED);
                paymentRepository.save(payment);
                return true;
            });
            payments += Boolean.TRUE.equals(expired) ? 1 : 0;
        }
        int bookings = 0;
        for (Booking candidate : bookingRepository.findUnpaidPastDeadline(now)) {
            Boolean expired = transaction.execute(status -> {
                Booking booking =
                        bookingRepository.lockById(candidate.getBookingId()).orElseThrow();
                boolean stillPayable =
                        paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(booking.getBookingId()).stream()
                                .anyMatch(p -> p.getStatus() == PaymentStatus.PENDING
                                        || p.getExpiresAt().isAfter(now));
                if (booking.getStatus() != BookingStatus.PENDING_PAYMENT || stillPayable) {
                    return false;
                }
                booking.setStatus(BookingStatus.EXPIRED);
                bookingRepository.save(booking);
                events.publishEvent(BookingEvent.of(BookingEvent.EXPIRED, booking));
                return true;
            });
            bookings += Boolean.TRUE.equals(expired) ? 1 : 0;
        }
        return new Result(payments, bookings);
    }
}
