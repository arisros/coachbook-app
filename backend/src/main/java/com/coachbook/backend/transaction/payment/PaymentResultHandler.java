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
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

// Turns a payment result (from the webhook or from a status check) into payment and booking changes.
@Component
public class PaymentResultHandler {

    private static final Logger log = LoggerFactory.getLogger(PaymentResultHandler.class);

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentEventRepository paymentEventRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private ApplicationEventPublisher events;

    @Autowired
    private Clock clock;

    // The event row and the status changes commit together; if anything fails, nothing is kept and mockpay sends the
    // webhook again. A repeated event id returns the outcome it got the first time.
    // READ_COMMITTED for the same reason as booking: after waiting for the payment lock, read what the other
    // transaction committed.
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public PaymentEventOutcome apply(PaymentResult result, String raw, PaymentEventSource source) {
        requireComplete(result);
        Payment payment =
                paymentRepository.lockByProviderRef(result.providerRef()).orElse(null);
        PaymentEvent event = paymentEventRepository
                .findByEventId(result.eventId())
                .orElseGet(() -> newEvent(result, raw, source, payment));
        if (event.getOutcome() != PaymentEventOutcome.RECEIVED) {
            log.info("event {} was already processed: {}", result.eventId(), event.getOutcome());
            return event.getOutcome();
        }
        PaymentEventOutcome outcome = decide(result, payment);
        event.setPayment(payment);
        event.setOutcome(outcome);
        paymentEventRepository.save(event);
        log.info("event {} {} for {}: {}", result.eventId(), result.type(), result.providerRef(), outcome);
        return outcome;
    }

    private PaymentEventOutcome decide(PaymentResult result, Payment payment) {
        if (payment == null) {
            return PaymentEventOutcome.REJECTED;
        }
        if (result.amount() == null || payment.getAmount().compareTo(result.amount()) != 0) {
            return PaymentEventOutcome.REJECTED;
        }
        Booking booking =
                bookingRepository.lockById(payment.getBooking().getBookingId()).orElseThrow();
        return switch (result.type()) {
            case PaymentResult.PAID -> paid(result, payment, booking);
            case PaymentResult.FAILED -> failed(payment);
            default -> PaymentEventOutcome.REJECTED;
        };
    }

    private PaymentEventOutcome paid(PaymentResult result, Payment payment, Booking booking) {
        if (payment.getStatus() == PaymentStatus.PAID || payment.getStatus() == PaymentStatus.REFUND_DUE) {
            return PaymentEventOutcome.IGNORED;
        }
        payment.setPaidAt(result.paidAt() == null ? LocalDateTime.now(clock).withNano(0) : result.paidAt());
        if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
            payment.setStatus(PaymentStatus.REFUND_DUE);
            paymentRepository.save(payment);
            return PaymentEventOutcome.IGNORED;
        }
        payment.setStatus(PaymentStatus.PAID);
        paymentRepository.save(payment);
        for (Payment other : paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(booking.getBookingId())) {
            if (other.getStatus() == PaymentStatus.PENDING) {
                other.setStatus(PaymentStatus.EXPIRED);
                paymentRepository.save(other);
            }
        }
        booking.setStatus(BookingStatus.CONFIRMED);
        bookingRepository.save(booking);
        events.publishEvent(BookingEvent.of(BookingEvent.CONFIRMED, booking));
        return PaymentEventOutcome.APPLIED;
    }

    private PaymentEventOutcome failed(Payment payment) {
        if (payment.getStatus() != PaymentStatus.PENDING) {
            return PaymentEventOutcome.IGNORED;
        }
        payment.setStatus(PaymentStatus.FAILED);
        paymentRepository.save(payment);
        return PaymentEventOutcome.APPLIED;
    }

    private PaymentEvent newEvent(PaymentResult result, String raw, PaymentEventSource source, Payment payment) {
        PaymentEvent event = new PaymentEvent();
        event.setEventId(result.eventId());
        event.setPayment(payment);
        event.setType(result.type());
        event.setSource(source);
        event.setOutcome(PaymentEventOutcome.RECEIVED);
        event.setRawPayload(raw);
        event.setReceivedAt(LocalDateTime.now(clock).withNano(0));
        return event;
    }

    private static void requireComplete(PaymentResult result) {
        if (result == null || result.eventId() == null || result.type() == null || result.providerRef() == null) {
            throw new IllegalArgumentException("A payment result needs eventId, type and providerRef");
        }
    }
}
