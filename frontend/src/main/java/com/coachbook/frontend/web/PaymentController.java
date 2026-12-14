package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.PaymentProcess;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// Payments are read-only here: they change only through results from the gateway, or "check status" asks for one.
@Controller
public class PaymentController extends AdminSupport {

    private final PaymentProcess paymentProcess;

    public PaymentController(PaymentProcess paymentProcess) {
        this.paymentProcess = paymentProcess;
    }

    @GetMapping("/admin/pembayaran")
    public String list(
            @RequestParam(required = false) String status, @RequestParam(required = false) String q, Model model) {
        page(model, "payment");
        model.addAttribute("status", status);
        model.addAttribute("q", q);
        try {
            model.addAttribute("rows", paymentProcess.getAll(status, q));
        } catch (BackendException e) {
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/pembayaran/list";
    }

    @GetMapping("/admin/pembayaran/{paymentId}")
    public String detail(@PathVariable Long paymentId, Model model, RedirectAttributes flash) {
        page(model, "payment");
        try {
            model.addAttribute("payment", paymentProcess.getById(paymentId));
            model.addAttribute("events", paymentProcess.events(paymentId));
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/pembayaran";
        }
        return "admin/pembayaran/detail";
    }

    @PostMapping("/admin/pembayaran/{paymentId}/cek")
    public String check(@PathVariable Long paymentId, RedirectAttributes flash) {
        try {
            var payment = paymentProcess.checkStatus(paymentId);
            flash.addFlashAttribute(
                    "notice", "Status dari mockpay: " + payment.statusLabel().text());
        } catch (BackendException e) {
            flash.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/pembayaran/" + paymentId;
    }
}
