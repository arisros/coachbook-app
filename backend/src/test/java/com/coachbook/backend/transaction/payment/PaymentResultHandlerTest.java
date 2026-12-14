package com.coachbook.backend.transaction.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.master.coach.Coach;
import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.notification.BookingEvent;
import com.coachbook.backend.transaction.booking.Booking;
import com.coachbook.backend.transaction.booking.BookingRepository;
import com.coachbook.backend.transaction.booking.BookingStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

@ExtendWith(MockitoExtension.class)
class PaymentResultHandlerTest {

    private static final LocalDateTime PAID_AT = LocalDateTime.of(2026, 12, 15, 10, 5);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentEventRepository paymentEventRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private ApplicationEventPublisher events;

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-12-15T03:06:00Z"), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private PaymentResultHandler handler;

    private Booking booking;
    private Payment payment;

    @BeforeEach
    void setUp() {
        Customer raka = new Customer();
        raka.setCustomerId(1L);
        raka.setCustomerName("Raka Pratama");
        raka.setEmail("raka.pratama@example.com");
        Coach made = new Coach();
        made.setCoachName("Coach Made");
        booking = new Booking();
        booking.setBookingId(5L);
        booking.setBookingNumber("BKG-20270109-0005");
        booking.setCustomer(raka);
        booking.setCoach(made);
        booking.setBookingDate(LocalDate.of(2027, 1, 9));
        booking.setStartTime(LocalTime.of(7, 0));
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        payment = new Payment();
        payment.setPaymentId(9L);
        payment.setPaymentNumber("PAY-20261215-0009");
        payment.setBooking(booking);
        payment.setAmount(new BigDecimal("350000"));
        payment.setStatus(PaymentStatus.PENDING);
        payment.setProviderRef("mp_abc");
        lenient().when(paymentRepository.lockByProviderRef("mp_abc")).thenReturn(Optional.of(payment));
        lenient().when(bookingRepository.lockById(5L)).thenReturn(Optional.of(booking));
        lenient().when(paymentEventRepository.findByEventId(any())).thenReturn(Optional.empty());
        lenient()
                .when(paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(5L))
                .thenReturn(List.of(payment));
    }

    @Test
    void testPaidConfirmsTheBooking() {
        PaymentEventOutcome outcome = handler.apply(paid("350000"), "{}", PaymentEventSource.WEBHOOK);

        assertEquals(PaymentEventOutcome.APPLIED, outcome);
        assertEquals(PaymentStatus.PAID, payment.getStatus());
        assertEquals(PAID_AT, payment.getPaidAt());
        assertEquals(BookingStatus.CONFIRMED, booking.getStatus());
        verify(events).publishEvent(BookingEvent.of(BookingEvent.CONFIRMED, booking));
    }

    @Test
    void testPaidClosesOtherOpenAttempts() {
        Payment older = new Payment();
        older.setStatus(PaymentStatus.PENDING);
        when(paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(5L)).thenReturn(List.of(payment, older));

        handler.apply(paid("350000"), "{}", PaymentEventSource.WEBHOOK);

        assertEquals(PaymentStatus.EXPIRED, older.getStatus());
    }

    @Test
    void testWrongAmountIsRejected() {
        PaymentEventOutcome outcome = handler.apply(paid("1000"), "{}", PaymentEventSource.WEBHOOK);

        assertEquals(PaymentEventOutcome.REJECTED, outcome);
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        assertEquals(BookingStatus.PENDING_PAYMENT, booking.getStatus());
    }

    @Test
    void testPaidAfterTheBookingWasCancelledNeedsARefund() {
        booking.setStatus(BookingStatus.CANCELLED);

        PaymentEventOutcome outcome = handler.apply(paid("350000"), "{}", PaymentEventSource.WEBHOOK);

        assertEquals(PaymentEventOutcome.IGNORED, outcome);
        assertEquals(PaymentStatus.REFUND_DUE, payment.getStatus());
        assertEquals(BookingStatus.CANCELLED, booking.getStatus());
        verify(events, never()).publishEvent(any());
    }

    @Test
    void testPaidTwiceIsIgnored() {
        payment.setStatus(PaymentStatus.PAID);

        assertEquals(PaymentEventOutcome.IGNORED, handler.apply(paid("350000"), "{}", PaymentEventSource.WEBHOOK));
    }

    @Test
    void testFailedKeepsTheBookingWaiting() {
        PaymentEventOutcome outcome = handler.apply(
                new PaymentResult("evt_2", PaymentResult.FAILED, "mp_abc", null, new BigDecimal("350000"), null),
                "{}",
                PaymentEventSource.WEBHOOK);

        assertEquals(PaymentEventOutcome.APPLIED, outcome);
        assertEquals(PaymentStatus.FAILED, payment.getStatus());
        assertEquals(BookingStatus.PENDING_PAYMENT, booking.getStatus());
    }

    @Test
    void testUnknownProviderRefIsRejected() {
        when(paymentRepository.lockByProviderRef("mp_zzz")).thenReturn(Optional.empty());

        PaymentEventOutcome outcome = handler.apply(
                new PaymentResult("evt_3", PaymentResult.PAID, "mp_zzz", null, BigDecimal.ONE, null),
                "{}",
                PaymentEventSource.WEBHOOK);

        assertEquals(PaymentEventOutcome.REJECTED, outcome);
    }

    @Test
    void testAlreadyProcessedEventChangesNothing() {
        PaymentEvent done = new PaymentEvent();
        done.setOutcome(PaymentEventOutcome.APPLIED);
        when(paymentEventRepository.findByEventId("evt_1")).thenReturn(Optional.of(done));

        assertEquals(PaymentEventOutcome.APPLIED, handler.apply(paid("350000"), "{}", PaymentEventSource.WEBHOOK));
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        verify(paymentEventRepository, never()).save(any());
    }

    @Test
    void testIncompleteResultIsRefused() {
        assertThrows(
                IllegalArgumentException.class,
                () -> handler.apply(
                        new PaymentResult(null, PaymentResult.PAID, "mp_abc", null, null, null),
                        "{}",
                        PaymentEventSource.WEBHOOK));
    }

    private static PaymentResult paid(String amount) {
        return new PaymentResult("evt_1", PaymentResult.PAID, "mp_abc", null, new BigDecimal(amount), PAID_AT);
    }
}
