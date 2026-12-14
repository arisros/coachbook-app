package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Coach;
import com.coachbook.frontend.master.WeeklyHours;
import com.coachbook.frontend.process.CoachProcess;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class CoachController extends AdminSupport {

    private final CoachProcess coachProcess;

    public CoachController(CoachProcess coachProcess) {
        this.coachProcess = coachProcess;
    }

    @GetMapping("/admin/coach")
    public String list(
            @RequestParam(required = false) String q, @RequestParam(required = false) String sport, Model model) {
        page(model, "coach");
        model.addAttribute("q", q);
        model.addAttribute("sport", sport);
        try {
            model.addAttribute("rows", coachProcess.getAll(q, sport));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/coach/list";
    }

    @GetMapping("/admin/coach/baru")
    public String add(Model model) {
        return form(model, Coach.blank(), WeeklyHours.empty(), null);
    }

    @GetMapping("/admin/coach/{coachId}/ubah")
    public String edit(@PathVariable Long coachId, Model model, RedirectAttributes flash) {
        try {
            return form(model, coachProcess.getById(coachId), coachProcess.hoursOf(coachId), null);
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/coach";
        }
    }

    // The coach and the week are two backend calls. If the week is refused the coach is already saved, so the form
    // opens again on that coach with the typed hours and the reason.
    @PostMapping("/admin/coach/simpan")
    public String save(
            @ModelAttribute Coach form,
            @RequestParam(name = "hours", required = false) List<String> hours,
            Model model,
            RedirectAttributes flash) {
        List<String> week = hours == null ? WeeklyHours.empty() : hours;
        try {
            coachProcess.save(form, week);
        } catch (CoachProcess.WeekRejected e) {
            Coach saved = new Coach(
                    e.coachId(),
                    form.coachName(),
                    form.phoneNumber(),
                    form.email(),
                    form.experienceYears(),
                    form.rating(),
                    form.bio(),
                    form.active());
            return form(model, saved, week, "Coach disimpan, tetapi jadwalnya belum: " + e.getMessage());
        } catch (IllegalArgumentException e) {
            return form(model, form, week, e.getMessage());
        } catch (BackendException e) {
            return form(model, form, week, e.getMessage());
        }
        flash.addFlashAttribute("notice", "Coach " + form.coachName() + " berhasil disimpan");
        return "redirect:/admin/coach";
    }

    @PostMapping("/admin/coach/{coachId}/hapus")
    public String delete(@PathVariable Long coachId, RedirectAttributes flash) {
        try {
            coachProcess.delete(coachId);
            flash.addFlashAttribute("notice", "Coach berhasil dihapus");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/coach";
    }

    private String form(Model model, Coach coach, List<String> hours, String error) {
        page(model, "coach");
        model.addAttribute("coach", coach);
        model.addAttribute("hours", hours);
        model.addAttribute("days", WeeklyHours.DAYS);
        model.addAttribute("error", error);
        return "admin/coach/form";
    }
}
