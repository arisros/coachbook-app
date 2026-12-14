package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Venue;
import com.coachbook.frontend.process.VenueProcess;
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
public class VenueController extends AdminSupport {

    private final VenueProcess venueProcess;

    public VenueController(VenueProcess venueProcess) {
        this.venueProcess = venueProcess;
    }

    @GetMapping("/admin/venue")
    public String list(
            @RequestParam(required = false) String q, @RequestParam(required = false) String city, Model model) {
        page(model, "venue");
        model.addAttribute("q", q);
        model.addAttribute("city", city);
        try {
            model.addAttribute("rows", venueProcess.getAll(q, city));
            model.addAttribute("cities", venueProcess.cities());
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("cities", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/venue/list";
    }

    @GetMapping("/admin/venue/baru")
    public String add(Model model) {
        return form(model, Venue.blank(), null);
    }

    @GetMapping("/admin/venue/{venueId}/ubah")
    public String edit(@PathVariable Long venueId, Model model, RedirectAttributes flash) {
        try {
            return form(model, venueProcess.getById(venueId), null);
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/venue";
        }
    }

    @PostMapping("/admin/venue/simpan")
    public String save(@ModelAttribute Venue form, Model model, RedirectAttributes flash) {
        try {
            venueProcess.save(form);
        } catch (BackendException e) {
            return form(model, form, e.getMessage());
        }
        flash.addFlashAttribute("notice", "Lapangan " + form.venueName() + " berhasil disimpan");
        return "redirect:/admin/venue";
    }

    @PostMapping("/admin/venue/{venueId}/hapus")
    public String delete(@PathVariable Long venueId, RedirectAttributes flash) {
        try {
            venueProcess.delete(venueId);
            flash.addFlashAttribute("notice", "Lapangan berhasil dihapus");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/venue";
    }

    private String form(Model model, Venue venue, String error) {
        page(model, "venue");
        model.addAttribute("venue", venue);
        model.addAttribute("error", error);
        return "admin/venue/form";
    }
}
