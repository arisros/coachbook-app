package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.WeeklyHours;
import com.coachbook.frontend.process.BookingProcess;
import com.coachbook.frontend.process.CatalogProcess;
import com.coachbook.frontend.process.PaymentProcess;
import com.coachbook.frontend.process.ProfileProcess;
import com.coachbook.frontend.security.CoachbookPrincipal;
import com.coachbook.frontend.transaction.BookingDay;
import com.coachbook.frontend.transaction.BookingView;
import com.coachbook.frontend.transaction.PaymentView;
import com.coachbook.frontend.transaction.SlotView;
import com.coachbook.frontend.transaction.TicketTab;
import com.coachbook.frontend.transaction.TrainingPackage;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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

    private static final int DAYS_IN_STRIP = 14;
    private static final List<String> MONTHS =
            List.of("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des");

    private final BookingProcess bookingProcess;
    private final PaymentProcess paymentProcess;
    private final CatalogProcess catalogProcess;
    private final ProfileProcess profileProcess;
    private final Clock clock;
    private final Fmt fmt;

    public MyBookingController(
            BookingProcess bookingProcess,
            PaymentProcess paymentProcess,
            CatalogProcess catalogProcess,
            ProfileProcess profileProcess,
            Clock clock,
            Fmt fmt) {
        this.bookingProcess = bookingProcess;
        this.paymentProcess = paymentProcess;
        this.catalogProcess = catalogProcess;
        this.profileProcess = profileProcess;
        this.clock = clock;
        this.fmt = fmt;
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
            Map<Long, Long> secondsToStart = new HashMap<>();
            tickets.rows().forEach(b -> secondsToStart.put(b.bookingId(), secondsToStart(b)));
            model.addAttribute("secondsToStart", secondsToStart);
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
        LocalDate today = LocalDate.now(clock);
        model.addAttribute("today", today.toString());
        try {
            var trainingPackage = catalogProcess.packageById(packageId);
            model.addAttribute("pkg", trainingPackage);
            model.addAttribute("sport", trainingPackage.sport().icon());
            addCoachAndVenue(model, trainingPackage);
            var week = bookingProcess.coachWeek(trainingPackage.coach().coachId());
            model.addAttribute("days", nextDays(today, date, week));
            hours(model, packageId, date, week);
            String phone = profileProcess.get(customerId(authentication)).phoneNumber();
            model.addAttribute("phoneMissing", phone == null || phone.isBlank());
        } catch (BackendException e) {
            model.addAttribute("error", e.getMessage());
        }
        return "me/baru";
    }

    // Only the free hours of one day, for the booking page to swap in when the day changes.
    @GetMapping("/me/booking/baru/jam")
    public String hours(@RequestParam Long packageId, @RequestParam String date, Model model) {
        model.addAttribute("date", date);
        try {
            var trainingPackage = catalogProcess.packageById(packageId);
            hours(
                    model,
                    packageId,
                    date,
                    bookingProcess.coachWeek(trainingPackage.coach().coachId()));
        } catch (BackendException e) {
            model.addAttribute("slotError", e.getMessage());
        }
        return "me/baru :: slotPanel";
    }

    private void hours(Model model, Long packageId, String date, BookingProcess.CoachWeek week) {
        model.addAttribute("workDays", week.summary());
        if (date == null || date.isBlank()) {
            model.addAttribute("dateLabel", "belum dipilih");
            return;
        }
        model.addAttribute("dateLabel", fmt.date(date));
        List<SlotView> slots = bookingProcess.slots(packageId, date);
        model.addAttribute("slots", slots);
        model.addAttribute("hasFreeSlot", slots.stream().anyMatch(SlotView::available));
    }

    // Who trains and where, to decide before booking. The page still works when either cannot be read.
    private void addCoachAndVenue(Model model, TrainingPackage trainingPackage) {
        try {
            model.addAttribute(
                    "coach", catalogProcess.coachById(trainingPackage.coach().coachId()));
        } catch (BackendException e) {
            model.addAttribute("coach", null);
        }
        try {
            model.addAttribute(
                    "venue", catalogProcess.venueById(trainingPackage.venue().venueId()));
        } catch (BackendException e) {
            model.addAttribute("venue", null);
        }
    }

    private static List<BookingDay> nextDays(LocalDate today, String selected, BookingProcess.CoachWeek week) {
        List<BookingDay> days = new ArrayList<>();
        for (int i = 0; i < DAYS_IN_STRIP; i++) {
            LocalDate day = today.plusDays(i);
            days.add(new BookingDay(
                    day.toString(),
                    WeeklyHours.DAYS.get(day.getDayOfWeek().getValue() - 1).substring(0, 3),
                    day.getDayOfMonth(),
                    MONTHS.get(day.getMonthValue() - 1),
                    week.workingDays().contains(day.getDayOfWeek()),
                    day.toString().equals(selected)));
        }
        return days;
    }

    @PostMapping("/me/booking/simpan")
    public String save(
            @RequestParam Long packageId,
            @RequestParam String date,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) String phoneNumber,
            Authentication authentication,
            RedirectAttributes flash) {
        try {
            if (startTime == null || startTime.isBlank()) {
                throw new IllegalArgumentException("Pilih jam mulai dari daftar jam kosong");
            }
            if (phoneNumber != null && !phoneNumber.isBlank()) {
                profileProcess.savePhone(customerId(authentication), phoneNumber);
            }
            BookingView booking = bookingProcess.addOwn(packageId, date, startTime, notes);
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
            model.addAttribute("secondsToStart", secondsToStart(booking));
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

    // Zero once the session has started. Booking times are wall-clock times at the venue, like the clock bean.
    private long secondsToStart(BookingView booking) {
        LocalDateTime start =
                LocalDateTime.of(LocalDate.parse(booking.bookingDate()), LocalTime.parse(booking.startTime()));
        return Math.max(Duration.between(LocalDateTime.now(clock), start).getSeconds(), 0);
    }

    private static Long customerId(Authentication authentication) {
        return ((CoachbookPrincipal) authentication.getPrincipal()).customerId();
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
