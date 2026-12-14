package com.coachbook.backend.transaction.booking;

import com.coachbook.backend.auth.CurrentUser;
import com.coachbook.backend.base.Status;
import com.coachbook.backend.schedule.SlotResponse;
import com.coachbook.backend.transaction.payment.Payment;
import com.coachbook.backend.transaction.payment.PaymentService;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/booking")
public class BookingController {

    @Autowired
    private BookingService bookingService;

    @Autowired
    private PaymentService paymentService;

    @GetMapping("/slots")
    public ResponseEntity<SlotResponse> getSlots(
            @RequestParam Long packageId, @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ResponseEntity.ok(new SlotResponse(bookingService.getSlots(packageId, date)));
    }

    // Returns the new booking and its payment with the mockpay checkout URL, so the caller can send the customer to
    // pay.
    // The booking is committed before mockpay is called; if mockpay is down the payment has no checkoutUrl yet.
    @PostMapping("/add")
    public ResponseEntity<BookingResponse> addBooking(@RequestBody Booking booking, @AuthenticationPrincipal Jwt jwt) {
        Booking saved = bookingService.saveBooking(booking, CurrentUser.from(jwt));
        Payment payment = paymentService.startCheckout(saved.getBookingId());
        return ResponseEntity.ok(new BookingResponse(List.of(saved), List.of(payment)));
    }

    @GetMapping("/getAll")
    public ResponseEntity<BookingResponse> getAllBooking(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(new BookingResponse(bookingService.getAllBooking(CurrentUser.from(jwt), date)));
    }

    @GetMapping("/getById/{bookingId}")
    public ResponseEntity<BookingResponse> getBookingById(
            @PathVariable Long bookingId, @AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(
                new BookingResponse(List.of(bookingService.getBookingById(bookingId, CurrentUser.from(jwt)))));
    }

    @PutMapping("/update/{bookingId}")
    public ResponseEntity<Status> updateBooking(@PathVariable Long bookingId, @RequestBody Booking booking) {
        bookingService.updateBooking(bookingId, booking);
        return ResponseEntity.ok(Status.success());
    }

    @PutMapping("/updateStatus/{bookingId}")
    public ResponseEntity<Status> updateStatus(
            @PathVariable Long bookingId,
            @RequestParam BookingStatus status,
            @RequestParam(required = false) String reason,
            @AuthenticationPrincipal Jwt jwt) {
        bookingService.updateStatus(bookingId, status, reason, CurrentUser.from(jwt));
        return ResponseEntity.ok(Status.success());
    }

    @DeleteMapping("/deleteById/{bookingId}")
    public ResponseEntity<Status> deleteBookingById(@PathVariable Long bookingId) {
        bookingService.deleteBookingById(bookingId);
        return ResponseEntity.ok(Status.success());
    }
}
