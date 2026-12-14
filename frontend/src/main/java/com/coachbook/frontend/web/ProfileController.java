package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.master.Customer;
import com.coachbook.frontend.process.ProfileProcess;
import com.coachbook.frontend.security.CoachbookPrincipal;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

@Controller
public class ProfileController {

    private final ProfileProcess profileProcess;

    public ProfileController(ProfileProcess profileProcess) {
        this.profileProcess = profileProcess;
    }

    @GetMapping("/me/profil")
    public String profile(Authentication authentication, Model model) {
        try {
            return form(model, profileProcess.get(customerId(authentication)), null);
        } catch (BackendException e) {
            return form(model, Customer.blank(), e.getMessage());
        }
    }

    @PostMapping("/me/profil")
    public String save(
            @ModelAttribute Customer form, Authentication authentication, Model model, RedirectAttributes flash) {
        try {
            profileProcess.save(customerId(authentication), form);
        } catch (BackendException e) {
            return form(model, form, e.getMessage());
        }
        flash.addFlashAttribute("notice", "Profil disimpan");
        return "redirect:/me/profil";
    }

    private static Long customerId(Authentication authentication) {
        return ((CoachbookPrincipal) authentication.getPrincipal()).customerId();
    }

    private static String form(Model model, Customer customer, String error) {
        model.addAttribute("page", "profile");
        model.addAttribute("customer", customer);
        model.addAttribute("error", error);
        return "me/profil";
    }
}
