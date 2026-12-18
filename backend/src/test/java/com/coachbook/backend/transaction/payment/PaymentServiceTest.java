package com.coachbook.backend.transaction.payment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.coachbook.backend.auth.CurrentUser;
import com.coachbook.backend.auth.Roles;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.master.customer.Customer;
import com.coachbook.backend.transaction.booking.Booking;
import com.coachbook.backend.transaction.booking.BookingRepository;
import com.coachbook.backend.transaction.booking.BookingStatus;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.transaction.support.SimpleTransactionStatus;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

@ExtendWith(MockitoExtension.class)
class PaymentServiceTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 15, 10, 0);
    private static final CurrentUser RAKA = new CurrentUser("raka", Roles.CUSTOMER, 1L, null);
    private static final CurrentUser NADIA = new CurrentUser("nadia", Roles.CUSTOMER, 2L, null);

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private BookingRepository bookingRepository;

    @Mock
    private MockpayClient mockpayClient;

    @Mock
    private TransactionTemplate transaction;

    @Spy
    private PaymentProperties properties = new PaymentProperties(
            "http://mockpay",
            "test-server-key-16+",
            "http://cb",
            null,
            WebhookVerifierTest.SECRET,
            Duration.ofMinutes(15),
            Duration.ofMinutes(5));

    @Spy
    private Clock clock = Clock.fixed(Instant.parse("2026-12-15T03:00:00Z"), ZoneId.of("Asia/Jakarta"));

    @InjectMocks
    private PaymentService paymentService;

    private Booking booking;
    private Payment lastSaved;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        Customer raka = new Customer();
        raka.setCustomerId(1L);
        booking = new Booking();
        booking.setBookingId(5L);
        booking.setBookingNumber("BKG-20270109-0005");
        booking.setCustomer(raka);
        booking.setTotalPrice(new BigDecimal("350000"));
        booking.setStatus(BookingStatus.PENDING_PAYMENT);
        lenient().when(bookingRepository.lockById(5L)).thenReturn(Optional.of(booking));
        lenient()
                .when(transaction.execute(any()))
                .thenAnswer(call -> ((TransactionCallback<Object>) call.getArgument(0))
                        .doInTransaction(new SimpleTransactionStatus()));
        lenient().when(paymentRepository.save(any())).thenAnswer(call -> {
            Payment saved = call.getArgument(0);
            if (saved.getPaymentId() == null) {
                saved.setPaymentId(21L);
            }
            lastSaved = saved;
            return saved;
        });
    }

    @Test
    void testNewPaymentCopiesThePriceAndGetsADeadline() {
        Payment payment = paymentService.newPayment(booking, null);

        assertEquals(new BigDecimal("350000"), payment.getAmount());
        assertEquals(PaymentMethod.QRIS, payment.getMethod());
        assertEquals(PaymentStatus.PENDING, payment.getStatus());
        assertEquals(NOW.plusMinutes(15), payment.getExpiresAt());
        assertEquals("PAY-20261215-0021", payment.getPaymentNumber());
    }

    @Test
    void testPayReusesTheOpenPayment() {
        Payment open = payment(PaymentStatus.PENDING, NOW.plusMinutes(10));
        open.setCheckoutUrl("http://mockpay/checkout/mp_1");
        when(paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(5L)).thenReturn(List.of(open));

        assertSame(open, paymentService.addPayment(request(PaymentMethod.VA), RAKA));
        verify(mockpayClient, never()).createCharge(any());
    }

    @Test
    void testPayAgainAfterAFailedAttempt() {
        when(paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(5L))
                .thenReturn(List.of(payment(PaymentStatus.FAILED, NOW.plusMinutes(10))));
        when(mockpayClient.createCharge(any()))
                .thenReturn(
                        new MockpayClient.Charge("mp_2", "http://mockpay/checkout/mp_2", "PENDING", null, null, null));
        when(paymentRepository.findById(21L)).thenAnswer(call -> Optional.of(lastSaved));

        Payment payment = paymentService.addPayment(request(PaymentMethod.VA), RAKA);

        assertEquals(PaymentMethod.VA, payment.getMethod());
        assertEquals("mp_2", payment.getProviderRef());
    }

    @Test
    void testAtMostThreeAttempts() {
        when(paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(5L))
                .thenReturn(List.of(
                        payment(PaymentStatus.FAILED, NOW.plusMinutes(1)),
                        payment(PaymentStatus.FAILED, NOW.plusMinutes(1)),
                        payment(PaymentStatus.EXPIRED, NOW.minusMinutes(1))));

        ServiceException e = assertThrows(ServiceException.class, () -> paymentService.addPayment(request(null), RAKA));

        assertEquals("Booking BKG-20270109-0005 already had 3 payment attempts; book again", e.getMessage());
    }

    @Test
    void testConfirmedBookingCannotBePaidAgain() {
        booking.setStatus(BookingStatus.CONFIRMED);

        ServiceException e = assertThrows(ServiceException.class, () -> paymentService.addPayment(request(null), RAKA));

        assertEquals("Booking BKG-20270109-0005 is CONFIRMED and cannot be paid", e.getMessage());
    }

    @Test
    void testCancellingClosesOpenPaymentsAndOwesBackPaidOnes() {
        Payment open = payment(PaymentStatus.PENDING, NOW.plusMinutes(10));
        Payment paid = payment(PaymentStatus.PAID, NOW.minusMinutes(5));
        Payment failed = payment(PaymentStatus.FAILED, NOW.minusMinutes(20));
        when(paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(5L)).thenReturn(List.of(open, paid, failed));

        paymentService.closePaymentsOfCancelledBooking(5L);

        assertEquals(PaymentStatus.EXPIRED, open.getStatus());
        assertEquals(PaymentStatus.REFUND_DUE, paid.getStatus());
        assertEquals(PaymentStatus.FAILED, failed.getStatus());
    }

    @Test
    void testCannotPayForSomeoneElse() {
        assertThrows(AccessDeniedException.class, () -> paymentService.addPayment(request(null), NADIA));
    }

    @Test
    void testMockpayDownLeavesThePaymentWithoutCheckout() {
        Payment payment = payment(PaymentStatus.PENDING, NOW.plusMinutes(15));
        when(mockpayClient.createCharge(payment)).thenThrow(new MockpayException("mockpay cannot be reached"));

        Payment result = paymentService.requestCharge(payment);

        assertSame(payment, result);
        assertNull(result.getCheckoutUrl());
    }

    private Payment payment(PaymentStatus status, LocalDateTime expiresAt) {
        Payment payment = new Payment();
        payment.setPaymentId(20L);
        payment.setBooking(booking);
        payment.setStatus(status);
        payment.setExpiresAt(expiresAt);
        return payment;
    }

    private Payment request(PaymentMethod method) {
        Payment request = new Payment();
        Booking stub = new Booking();
        stub.setBookingId(5L);
        request.setBooking(stub);
        request.setMethod(method);
        return request;
    }
}
