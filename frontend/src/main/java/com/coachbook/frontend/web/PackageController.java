package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.PackageProcess;
import com.coachbook.frontend.transaction.PackageForm;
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
public class PackageController extends AdminSupport {

    private final PackageProcess packageProcess;

    public PackageController(PackageProcess packageProcess) {
        this.packageProcess = packageProcess;
    }

    @GetMapping("/admin/paket")
    public String list(
            @RequestParam(required = false) String q, @RequestParam(required = false) String sport, Model model) {
        page(model, "package");
        model.addAttribute("q", q);
        model.addAttribute("sport", sport);
        try {
            model.addAttribute("rows", packageProcess.getAll(q, sport));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/paket/list";
    }

    @GetMapping("/admin/paket/baru")
    public String add(Model model) {
        return form(model, PackageForm.blank(), null);
    }

    @GetMapping("/admin/paket/{packageId}/ubah")
    public String edit(@PathVariable Long packageId, Model model, RedirectAttributes flash) {
        try {
            return form(model, packageProcess.getById(packageId).toForm(), null);
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/paket";
        }
    }

    @PostMapping("/admin/paket/simpan")
    public String save(@ModelAttribute PackageForm form, Model model, RedirectAttributes flash) {
        try {
            packageProcess.save(form);
        } catch (IllegalArgumentException | BackendException e) {
            return form(model, form, e.getMessage());
        }
        flash.addFlashAttribute("notice", "Paket " + form.packageName() + " berhasil disimpan");
        return "redirect:/admin/paket";
    }

    @PostMapping("/admin/paket/{packageId}/hapus")
    public String delete(@PathVariable Long packageId, RedirectAttributes flash) {
        try {
            packageProcess.delete(packageId);
            flash.addFlashAttribute("notice", "Paket berhasil dihapus");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/paket";
    }

    private String form(Model model, PackageForm form, String error) {
        page(model, "package");
        model.addAttribute("form", form);
        model.addAttribute("error", error);
        try {
            model.addAttribute("coaches", PickerOption.coaches(packageProcess.coaches()));
            model.addAttribute("sports", PickerOption.sports(packageProcess.sports()));
            model.addAttribute("venues", PickerOption.venues(packageProcess.venues()));
        } catch (BackendException e) {
            model.addAttribute("coaches", List.of());
            model.addAttribute("sports", List.of());
            model.addAttribute("venues", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/paket/form";
    }
}
