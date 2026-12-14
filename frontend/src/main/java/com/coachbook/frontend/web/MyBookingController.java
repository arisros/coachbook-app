package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.BookingProcess;
import com.coachbook.frontend.process.CatalogProcess;
import com.coachbook.frontend.process.PaymentProcess;
import com.coachbook.frontend.process.ProfileProcess;
import com.coachbook.frontend.security.CoachbookPrincipal;
import com.coachbook.frontend.transaction.BookingView;
import com.coachbook.frontend.transaction.PaymentView;
import com.coachbook.frontend.transaction.TicketTab;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// The customer's own bookings: tickets, a new booking, and the bill that leads to the payment page.
@Controller
public class MyBookingController {

    private final BookingProcess bookingProcess;
    private final PaymentProcess paymentProcess;
    private final CatalogProcess catalogProcess;
    private final ProfileProcess profileProcess;
    private final Clock clock;

    public MyBookingController(
            BookingProcess bookingProcess,
            PaymentProcess paymentProcess,
            CatalogProcess catalogProcess,
            ProfileProcess profileProcess,
            Clock clock) {
        this.bookingProcess = bookingProcess;
        this.paymentProcess = paymentProcess;
        this.catalogProcess = catalogProcess;
        this.profileProcess = profileProcess;
        this.clock = clock;
    }

    @GetMapping("/me/booking")
    public String tickets(@RequestParam(required = false) String tab, Model model) {
        TicketTab current = TicketTab.of(tab);
        model.addAttribute("page", "bookings");
        model.addAttribute("tab", current);
        model.addAttribute("tabs", TicketTab.values());
        try {
            var tickets = bookingProcess.tickets(current);
            model.addAttribute("rows", tickets.rows());
            model.addAttribute("counts", tickets.counts());
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("counts", java.util.Map.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "me/booking";
    }

    // The package comes from the catalog; the day is picked here, then the free hours are shown.
    @GetMapping("/me/booking/baru")
    public String form(
            @RequestParam Long packageId,
            @RequestParam(required = false) String date,
            Authentication authentication,
            Model model) {
        model.addAttribute("page", "packages");
        model.addAttribute("date", date);
        try {
            var trainingPackage = catalogProcess.packageById(packageId);
            model.addAttribute("pkg", trainingPackage);
            model.addAttribute("sport", trainingPackage.sport().icon());
            if (date != null && !date.isBlank()) {
                model.addAttribute("slots", bookingProcess.slots(packageId, date));
            }
            Long customerId = ((CoachbookPrincipal) authentication.getPrincipal()).customerId();
            String phone = profileProcess.get(customerId).phoneNumber();
            model.addAttribute("phoneMissing", phone == null || phone.isBlank());
        } catch (BackendException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "me/baru";
    }

    @PostMapping("/me/booking/simpan")
    public String save(
            @RequestParam Long packageId,
            @RequestParam String date,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) Integer participants,
            @RequestParam(required = false) String notes,
            RedirectAttributes flash) {
        try {
            if (startTime == null || startTime.isBlank()) {
                throw new IllegalArgumentException("Pilih jam mulai dari daftar jam kosong");
            }
            BookingView booking = bookingProcess.addOwn(packageId, date, startTime, participants, notes);
            return "redirect:/me/booking/" + booking.bookingId();
        } catch (IllegalArgumentException | BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/me/booking/baru?packageId=" + packageId + "&date=" + encode(date);
        }
    }

    @GetMapping("/me/booking/{bookingId}")
    public String bill(@PathVariable Long bookingId, Model model, RedirectAttributes flash) {
        model.addAttribute("page", "bookings");
        try {
            BookingView booking = bookingProcess.getById(bookingId);
            List<PaymentView> payments = paymentProcess.forBooking(bookingId);
            PaymentView open =
                    payments.stream().filter(PaymentView::isOpen).findFirst().orElse(null);
            model.addAttribute("booking", booking);
            model.addAttribute("payments", payments);
            model.addAttribute("open", open);
            model.addAttribute("sport", booking.sportIcon());
            model.addAttribute("attempts", payments.size());
            model.addAttribute("secondsLeft", open == null ? 0 : secondsLeft(open));
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/me/booking";
        }
        return "me/tagihan";
    }

    @PostMapping("/me/booking/{bookingId}/bayar")
    public String pay(
            @PathVariable Long bookingId, @RequestParam(required = false) String method, RedirectAttributes flash) {
        try {
            PaymentView payment = paymentProcess.pay(bookingId, method);
            if (payment.checkoutUrl() != null) {
                return "redirect:" + payment.checkoutUrl();
            }
            flash.addFlashAttribute("error", "Halaman bayar belum siap. Coba lagi sebentar lagi.");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/me/booking/" + bookingId;
    }

    @PostMapping("/me/booking/{bookingId}/cek")
    public String check(@PathVariable Long bookingId, @RequestParam Long paymentId, RedirectAttributes flash) {
        try {
            PaymentView payment = paymentProcess.checkStatus(paymentId);
            flash.addFlashAttribute(
                    "notice",
                    payment.statusLabel().text().equals("Dibayar")
                            ? "Pembayaran diterima. Booking terkonfirmasi."
                            : "Status pembayaran: " + payment.statusLabel().text());
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/me/booking/" + bookingId;
    }

    @PostMapping("/me/booking/{bookingId}/batal")
    public String cancel(
            @PathVariable Long bookingId, @RequestParam(required = false) String reason, RedirectAttributes flash) {
        try {
            bookingProcess.setStatus(bookingId, "CANCELLED", reason);
            flash.addFlashAttribute("notice", "Booking dibatalkan");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/me/booking/" + bookingId;
    }

    private long secondsLeft(PaymentView open) {
        long seconds = Duration.between(LocalDateTime.now(clock), LocalDateTime.parse(open.expiresAt()))
                .getSeconds();
        return Math.max(seconds, 0);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
