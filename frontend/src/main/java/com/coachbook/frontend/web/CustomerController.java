package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Customer;
import com.coachbook.frontend.process.CustomerProcess;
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
public class CustomerController extends AdminSupport {

    private final CustomerProcess customerProcess;

    public CustomerController(CustomerProcess customerProcess) {
        this.customerProcess = customerProcess;
    }

    @GetMapping("/admin/customer")
    public String list(@RequestParam(required = false) String q, Model model) {
        page(model, "customer");
        model.addAttribute("q", q);
        try {
            model.addAttribute("rows", customerProcess.getAll(q));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/customer/list";
    }

    @GetMapping("/admin/customer/baru")
    public String add(Model model) {
        return form(model, Customer.blank(), null);
    }

    @GetMapping("/admin/customer/{customerId}/ubah")
    public String edit(@PathVariable Long customerId, Model model, RedirectAttributes flash) {
        try {
            return form(model, customerProcess.getById(customerId), null);
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/customer";
        }
    }

    @PostMapping("/admin/customer/simpan")
    public String save(@ModelAttribute Customer form, Model model, RedirectAttributes flash) {
        try {
            customerProcess.save(form);
        } catch (BackendException e) {
            return form(model, form, e.getMessage());
        }
        flash.addFlashAttribute("notice", "Pelanggan " + form.customerName() + " berhasil disimpan");
        return "redirect:/admin/customer";
    }

    @PostMapping("/admin/customer/{customerId}/hapus")
    public String delete(@PathVariable Long customerId, RedirectAttributes flash) {
        try {
            customerProcess.delete(customerId);
            flash.addFlashAttribute("notice", "Pelanggan berhasil dihapus");
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/customer";
    }

    private String form(Model model, Customer customer, String error) {
        page(model, "customer");
        model.addAttribute("customer", customer);
        model.addAttribute("error", error);
        return "admin/customer/form";
    }
}
