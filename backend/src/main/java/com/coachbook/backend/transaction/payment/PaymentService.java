package com.coachbook.backend.transaction.payment;

import com.coachbook.backend.auth.CurrentUser;
import com.coachbook.backend.base.Numbers;
import com.coachbook.backend.base.ServiceException;
import com.coachbook.backend.transaction.booking.Booking;
import com.coachbook.backend.transaction.booking.BookingRepository;
import com.coachbook.backend.transaction.booking.BookingStatus;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

// Calls to mockpay happen outside database transactions, so a slow gateway never holds a row lock.
@Service
public class PaymentService {

    static final int MAX_ATTEMPTS = 3;

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentEventRepository paymentEventRepository;

    @Autowired
    private BookingRepository bookingRepository;

    @Autowired
    private PaymentResultHandler resultHandler;

    @Autowired
    private MockpayClient mockpayClient;

    @Autowired
    private PaymentProperties properties;

    @Autowired
    private TransactionTemplate transaction;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private Clock clock;

    // Runs inside the transaction that saves the booking: no booking exists without its first payment.
    public Payment newPayment(Booking booking, PaymentMethod method) {
        Payment payment = new Payment();
        payment.setBooking(booking);
        payment.setAmount(booking.getTotalPrice());
        payment.setMethod(method == null ? PaymentMethod.QRIS : method);
        payment.setStatus(PaymentStatus.PENDING);
        payment.setExpiresAt(
                LocalDateTime.now(clock).plus(properties.expiresIn()).withNano(0));
        payment.setPaymentNumber(Numbers.placeholder());
        Payment saved = paymentRepository.save(payment);
        saved.setPaymentNumber(Numbers.dated("PAY", LocalDate.now(clock), saved.getPaymentId()));
        return saved;
    }

    // Asks mockpay for a checkout page. If mockpay is down the payment stays without one; "pay" or "check status"
    // tries again later.
    public Payment requestCharge(Payment payment) {
        MockpayClient.Charge charge;
        try {
            charge = mockpayClient.createCharge(payment);
        } catch (MockpayException e) {
            log.warn("no checkout page for {} yet: {}", payment.getPaymentNumber(), e.getMessage());
            return payment;
        }
        return transaction.execute(status -> {
            Payment stored = paymentRepository.findById(payment.getPaymentId()).orElseThrow();
            stored.setProviderRef(charge.providerRef());
            stored.setCheckoutUrl(charge.checkoutUrl());
            return paymentRepository.save(stored);
        });
    }

    // The payment a new booking should be paid with, with its checkout page.
    public Payment startCheckout(Long bookingId) {
        Payment open = paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(bookingId).stream()
                .filter(p -> p.getStatus() == PaymentStatus.PENDING)
                .findFirst()
                .orElseThrow(() -> new ServiceException("Booking with id " + bookingId + " has no open payment"));
        return open.getCheckoutUrl() == null ? requestCharge(open) : open;
    }

    // POST /payment/add: pay for a booking. Returns the open payment if there is one, otherwise starts a new attempt
    // (after a failed or expired one), at most MAX_ATTEMPTS per booking.
    public Payment addPayment(Payment request, CurrentUser user) {
        Long bookingId =
                request.getBooking() == null ? null : request.getBooking().getBookingId();
        if (bookingId == null) {
            throw new ServiceException("Field booking.bookingId is required");
        }
        Payment payment = transaction.execute(status -> {
            Booking booking = bookingRepository
                    .lockById(bookingId)
                    .orElseThrow(() -> new ServiceException("Booking with id " + bookingId + " not found"));
            user.requireAdminOrCustomer(booking.getCustomer().getCustomerId());
            if (booking.getStatus() != BookingStatus.PENDING_PAYMENT) {
                throw new ServiceException(
                        "Booking " + booking.getBookingNumber() + " is " + booking.getStatus() + " and cannot be paid");
            }
            LocalDateTime now = LocalDateTime.now(clock);
            List<Payment> payments = paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(bookingId);
            for (Payment p : payments) {
                if (p.getStatus() == PaymentStatus.PENDING && p.getExpiresAt().isAfter(now)) {
                    return p;
                }
            }
            if (payments.size() >= MAX_ATTEMPTS) {
                throw new ServiceException("Booking " + booking.getBookingNumber() + " already had " + MAX_ATTEMPTS
                        + " payment attempts; book again");
            }
            return newPayment(booking, request.getMethod());
        });
        return payment.getCheckoutUrl() == null ? requestCharge(payment) : payment;
    }

    public List<Payment> getAllPayment(CurrentUser user, PaymentStatus status) {
        if (user.isAdmin()) {
            return status == null
                    ? paymentRepository.findAllByOrderByPaymentIdDesc()
                    : paymentRepository.findByStatusOrderByPaymentIdDesc(status);
        }
        if (user.isCustomer(user.customerId())) {
            return paymentRepository.findByBookingCustomerCustomerIdOrderByPaymentIdDesc(user.customerId());
        }
        return List.of();
    }

    public Payment getPaymentById(Long paymentId, CurrentUser user) {
        Payment payment = paymentRepository
                .findById(paymentId)
                .orElseThrow(() -> new ServiceException("Payment with id " + paymentId + " not found"));
        user.requireAdminOrCustomer(payment.getBooking().getCustomer().getCustomerId());
        return payment;
    }

    public List<PaymentEvent> getEvents(Long paymentId, CurrentUser user) {
        getPaymentById(paymentId, user);
        return paymentEventRepository.findByPaymentPaymentIdOrderByIdDesc(paymentId);
    }

    // Reconciliation: ask mockpay directly, for when the customer paid but the webhook never arrived. The result goes
    // through the same handler as a webhook, under mockpay's event id, so a late webhook becomes a duplicate.
    public Payment checkStatus(Long paymentId, CurrentUser user) {
        Payment payment = getPaymentById(paymentId, user);
        if (payment.getStatus() == PaymentStatus.PAID || payment.getStatus() == PaymentStatus.REFUND_DUE) {
            return payment;
        }
        if (payment.getProviderRef() == null) {
            return payment.getStatus() == PaymentStatus.PENDING ? requestCharge(payment) : payment;
        }
        MockpayClient.Charge charge;
        try {
            charge = mockpayClient.getCharge(payment.getProviderRef());
        } catch (MockpayException e) {
            throw new ServiceException("Cannot check payment " + payment.getPaymentNumber() + ": " + e.getMessage());
        }
        String type = switch (charge.status()) {
            case "PAID" -> PaymentResult.PAID;
            case "FAILED" -> PaymentResult.FAILED;
            default -> null;
        };
        if (type != null && charge.lastEventId() != null) {
            PaymentResult result = new PaymentResult(
                    charge.lastEventId(),
                    type,
                    charge.providerRef(),
                    payment.getPaymentNumber(),
                    charge.amount(),
                    charge.paidAt());
            resultHandler.apply(result, json(result), PaymentEventSource.RECONCILE);
        }
        return paymentRepository.findById(paymentId).orElseThrow();
    }

    // Called by booking delete and cancel, inside their transaction.
    public void requireNoMoneyReceived(Booking booking) {
        if (paymentRepository.existsByBookingBookingIdAndStatusIn(
                booking.getBookingId(), List.of(PaymentStatus.PAID, PaymentStatus.REFUND_DUE))) {
            throw new ServiceException(
                    "Booking " + booking.getBookingNumber() + " has a received payment; cancel it instead of deleting");
        }
    }

    public void deletePaymentsOf(Long bookingId) {
        paymentEventRepository.deleteAllForBooking(bookingId);
        paymentRepository.deleteByBookingBookingId(bookingId);
    }

    // Money already received for a cancelled booking is owed back, so it shows up in the admin's refund list.
    public void closePaymentsOfCancelledBooking(Long bookingId) {
        for (Payment p : paymentRepository.findByBookingBookingIdOrderByPaymentIdDesc(bookingId)) {
            if (p.getStatus() == PaymentStatus.PENDING) {
                p.setStatus(PaymentStatus.EXPIRED);
                paymentRepository.save(p);
            } else if (p.getStatus() == PaymentStatus.PAID) {
                p.setStatus(PaymentStatus.REFUND_DUE);
                paymentRepository.save(p);
            }
        }
    }

    private String json(PaymentResult result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Cannot write the payment result", e);
        }
    }
}
