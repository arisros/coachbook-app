package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Sport;
import com.coachbook.frontend.process.SportProcess;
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
public class SportController extends AdminSupport {

    private final SportProcess sportProcess;

    public SportController(SportProcess sportProcess) {
        this.sportProcess = sportProcess;
    }

    @GetMapping("/admin/sport")
    public String list(@RequestParam(required = false) String q, Model model) {
        page(model, "sport");
        model.addAttribute("q", q);
        try {
            model.addAttribute("rows", sportProcess.getAll(q));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/sport/list";
    }

    @GetMapping("/admin/sport/baru")
    public String add(Model model) {
        return form(model, Sport.blank(), null);
    }

    @GetMapping("/admin/sport/{sportId}/ubah")
    public String edit(@PathVariable Long sportId, Model model, RedirectAttributes flash) {
        try {
            return form(model, sportProcess.getById(sportId), null);
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/sport";
        }
    }

    @PostMapping("/admin/sport/simpan")
    public String save(@ModelAttribute Sport form, Model model, RedirectAttributes flash) {
        try {
            sportProcess.save(form);
        } catch (BackendException e) {
            return form(model, form, e.getMessage());
        }
        flash.addFlashAttribute("notice", "Olahraga " + form.sportName() + " berhasil disimpan");
        return "redirect:/admin/sport";
    }

    @PostMapping("/admin/sport/{sportId}/hapus")
    public String delete(@PathVariable Long sportId, RedirectAttributes flash) {
        try {
            sportProcess.delete(sportId);
            flash.addFlashAttribute("notice", "Olahraga berhasil dihapus");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/sport";
    }

    private String form(Model model, Sport sport, String error) {
        page(model, "sport");
        model.addAttribute("sport", sport);
        model.addAttribute("error", error);
        return "admin/sport/form";
    }
}
