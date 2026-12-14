package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.BookingProcess;
import com.coachbook.frontend.process.PaymentProcess;
import com.coachbook.frontend.transaction.BookingView;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class BookingController extends AdminSupport {

    private final BookingProcess bookingProcess;
    private final PaymentProcess paymentProcess;

    public BookingController(BookingProcess bookingProcess, PaymentProcess paymentProcess) {
        this.bookingProcess = bookingProcess;
        this.paymentProcess = paymentProcess;
    }

    @GetMapping("/admin/booking")
    public String list(
            @RequestParam(required = false) String date,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String q,
            Model model) {
        page(model, "booking");
        model.addAttribute("date", date);
        model.addAttribute("status", status);
        model.addAttribute("q", q);
        try {
            model.addAttribute("rows", bookingProcess.getAll(date, status, q));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/booking/list";
    }

    // Step 1 picks customer, package and day; once those are in the URL, step 2 shows the free hours.
    @GetMapping("/admin/booking/baru")
    public String add(
            @RequestParam(required = false) Long customerId,
            @RequestParam(required = false) String customerLabel,
            @RequestParam(required = false) Long packageId,
            @RequestParam(required = false) String packageLabel,
            @RequestParam(required = false) String date,
            Model model) {
        page(model, "booking");
        model.addAttribute("customerId", customerId);
        model.addAttribute("customerLabel", customerLabel);
        model.addAttribute("packageId", packageId);
        model.addAttribute("packageLabel", packageLabel);
        model.addAttribute("date", date);
        try {
            model.addAttribute("customers", PickerOption.customers(bookingProcess.customers()));
            model.addAttribute("packages", PickerOption.packages(bookingProcess.activePackages()));
            if (packageId != null && date != null && !date.isBlank()) {
                model.addAttribute("slots", bookingProcess.slots(packageId, date));
            }
        } catch (BackendException e) {
            model.addAttribute("customers", List.of());
            model.addAttribute("packages", List.of());
            model.addAttribute("error", e.getMessage());
        }
        return "admin/booking/baru";
    }

    @PostMapping("/admin/booking/simpan")
    public String save(
            @RequestParam(required = false) Long customerId,
            @RequestParam Long packageId,
            @RequestParam String date,
            @RequestParam(required = false) String startTime,
            @RequestParam(required = false) Integer participants,
            @RequestParam(required = false) String notes,
            @RequestParam(required = false) String customerLabel,
            @RequestParam(required = false) String packageLabel,
            Model model,
            RedirectAttributes flash) {
        try {
            if (startTime == null || startTime.isBlank()) {
                throw new IllegalArgumentException("Pilih jam mulai dari daftar jam kosong");
            }
            BookingView booking = bookingProcess.add(customerId, packageId, date, startTime, participants, notes);
            flash.addFlashAttribute("notice", "Booking " + booking.bookingNumber() + " dibuat, menunggu pembayaran");
            return "redirect:/admin/booking/" + booking.bookingId();
        } catch (IllegalArgumentException | BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/booking/baru?customerId=" + (customerId == null ? "" : customerId)
                    + "&packageId=" + packageId + "&date=" + date
                    + "&customerLabel=" + encode(customerLabel) + "&packageLabel=" + encode(packageLabel);
        }
    }

    @GetMapping("/admin/booking/{bookingId}")
    public String detail(@PathVariable Long bookingId, Model model, RedirectAttributes flash) {
        page(model, "booking");
        try {
            model.addAttribute("booking", bookingProcess.getById(bookingId));
            model.addAttribute("payments", paymentProcess.forBooking(bookingId));
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/booking";
        }
        return "admin/booking/detail";
    }

    @PostMapping("/admin/booking/{bookingId}/pindah")
    public String move(
            @PathVariable Long bookingId,
            @RequestParam String date,
            @RequestParam String startTime,
            @RequestParam Integer participants,
            @RequestParam(required = false) String notes,
            RedirectAttributes flash) {
        try {
            bookingProcess.move(bookingId, date, startTime, participants, notes);
            flash.addFlashAttribute("notice", "Jadwal booking diubah");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/booking/" + bookingId;
    }

    @PostMapping("/admin/booking/{bookingId}/status")
    public String status(
            @PathVariable Long bookingId,
            @RequestParam String status,
            @RequestParam(required = false) String reason,
            @RequestParam(required = false) String back,
            RedirectAttributes flash) {
        try {
            bookingProcess.setStatus(bookingId, status, reason);
            flash.addFlashAttribute(
                    "notice", "CANCELLED".equals(status) ? "Booking dibatalkan" : "Booking ditandai selesai");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "list".equals(back) ? "redirect:/admin/booking" : "redirect:/admin/booking/" + bookingId;
    }

    @PostMapping("/admin/booking/{bookingId}/hapus")
    public String delete(@PathVariable Long bookingId, RedirectAttributes flash) {
        try {
            bookingProcess.delete(bookingId);
            flash.addFlashAttribute("notice", "Booking berhasil dihapus");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/booking/" + bookingId;
        }
        return "redirect:/admin/booking";
    }

    private static String encode(String value) {
        return value == null ? "" : java.net.URLEncoder.encode(value, java.nio.charset.StandardCharsets.UTF_8);
    }
}
