package com.coachbook.mockpay.checkout;

import com.coachbook.mockpay.MockpayProperties;
import com.coachbook.mockpay.charge.Charge;
import com.coachbook.mockpay.charge.ChargeException;
import com.coachbook.mockpay.charge.ChargeService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// The pages a paying customer sees. In a real gateway this is where the card or QR payment happens.
@Controller
public class CheckoutController {

    private final ChargeService chargeService;
    private final MockpayProperties properties;

    public CheckoutController(ChargeService chargeService, MockpayProperties properties) {
        this.chargeService = chargeService;
        this.properties = properties;
    }

    @GetMapping("/")
    public String index(Model model) {
        if (!properties.indexEnabled()) {
            model.addAttribute("error", "Daftar tagihan dimatikan di server ini.");
            return "not-found";
        }
        model.addAttribute("charges", chargeService.recent());
        return "index";
    }

    @GetMapping("/checkout/{providerRef}")
    public String checkout(@PathVariable String providerRef, Model model) {
        Charge charge;
        try {
            charge = chargeService.get(providerRef);
        } catch (ChargeException e) {
            model.addAttribute("error", e.getMessage());
            return "not-found";
        }
        model.addAttribute("charge", charge);
        model.addAttribute("expired", chargeService.isExpired(charge));
        return "checkout";
    }

    @PostMapping("/checkout/{providerRef}/pay")
    public String pay(@PathVariable String providerRef, RedirectAttributes redirect) {
        return act(providerRef, redirect, () -> chargeService.pay(providerRef));
    }

    @PostMapping("/checkout/{providerRef}/fail")
    public String fail(@PathVariable String providerRef, RedirectAttributes redirect) {
        return act(providerRef, redirect, () -> chargeService.fail(providerRef));
    }

    @PostMapping("/checkout/{providerRef}/resend")
    public String resend(@PathVariable String providerRef, RedirectAttributes redirect) {
        return act(providerRef, redirect, () -> chargeService.resend(providerRef));
    }

    private static String act(String providerRef, RedirectAttributes redirect, Runnable action) {
        try {
            action.run();
        } catch (ChargeException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/checkout/" + providerRef;
    }
}
