package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.BookingProcess;
import com.coachbook.frontend.process.CoachAreaProcess;
import com.coachbook.frontend.security.CoachbookPrincipal;
import com.coachbook.frontend.transaction.BookingView;
import com.fasterxml.jackson.databind.JsonNode;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// The coach area: one day of sessions at a time, and marking a session as done.
@Controller
public class AreaController {

    private final CoachAreaProcess coachArea;
    private final BookingProcess bookingProcess;
    private final Clock clock;

    public AreaController(CoachAreaProcess coachArea, BookingProcess bookingProcess, Clock clock) {
        this.coachArea = coachArea;
        this.bookingProcess = bookingProcess;
        this.clock = clock;
    }

    @GetMapping("/coach/jadwal")
    public String schedule(@RequestParam(required = false) String date, Authentication authentication, Model model) {
        LocalDate day = parse(date);
        model.addAttribute("menu", Menus.coach());
        model.addAttribute("page", "schedule");
        model.addAttribute("day", day);
        model.addAttribute("previousWeek", day.minusDays(7));
        model.addAttribute("nextWeek", day.plusDays(7));
        try {
            Long coachId = ((CoachbookPrincipal) authentication.getPrincipal()).coachId();
            List<BookingView> sessions = coachArea.sessions();
            JsonNode availability = coachArea.availability(coachId);
            model.addAttribute("week", coachArea.week(day, sessions, availability));
            model.addAttribute("agenda", coachArea.agenda(day, sessions, availability));
            model.addAttribute("hours", coachArea.hoursText(availability));
            model.addAttribute("days", com.coachbook.frontend.master.WeeklyHours.DAYS);
        } catch (BackendException e) {
            model.addAttribute("backendError", e.getMessage());
        }
        return "coach/jadwal";
    }

    @PostMapping("/coach/booking/{bookingId}/selesai")
    public String complete(
            @PathVariable Long bookingId, @RequestParam(required = false) String date, RedirectAttributes flash) {
        try {
            bookingProcess.setStatus(bookingId, "COMPLETED", null);
            flash.addFlashAttribute("notice", "Sesi ditandai selesai");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/coach/jadwal" + (date == null || date.isBlank() ? "" : "?date=" + parse(date));
    }

    @GetMapping("/coach/paket")
    public String packages(Authentication authentication, Model model) {
        model.addAttribute("menu", Menus.coach());
        model.addAttribute("page", "packages");
        try {
            Long coachId = ((CoachbookPrincipal) authentication.getPrincipal()).coachId();
            model.addAttribute("rows", coachArea.ownPackages(coachId));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "coach/paket";
    }

    private LocalDate parse(String date) {
        try {
            return date == null || date.isBlank() ? LocalDate.now(clock) : LocalDate.parse(date);
        } catch (DateTimeParseException e) {
            return LocalDate.now(clock);
        }
    }
}
