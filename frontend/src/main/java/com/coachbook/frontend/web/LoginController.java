package com.coachbook.frontend.web;

import com.coachbook.frontend.FrontendProperties;
import com.coachbook.frontend.security.CoachbookPrincipal;
import com.coachbook.frontend.security.LoginSession;
import com.coachbook.frontend.security.Roles;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

@Controller
public class LoginController {

    static final String NOT_CONFIGURED = "not-configured";

    private final FrontendProperties properties;
    private final boolean googleConfigured;

    public LoginController(
            FrontendProperties properties,
            @Value("${spring.security.oauth2.client.registration.google.client-id}") String googleClientId) {
        this.properties = properties;
        this.googleConfigured = !NOT_CONFIGURED.equals(googleClientId) && !googleClientId.isBlank();
    }

    @GetMapping("/login")
    public String login(
            @RequestParam(required = false) String mode,
            HttpServletRequest request,
            Authentication authentication,
            Model model) {
        if (authentication != null && authentication.getPrincipal() instanceof CoachbookPrincipal user) {
            return "redirect:" + Roles.homeOf(user.role());
        }
        LoginSession.Failure failure = LoginSession.takeFailure(request);
        model.addAttribute("failure", failure == null ? null : failure.message());
        String chosen = failure != null && failure.mode() != null ? failure.mode() : mode;
        model.addAttribute("mode", LoginSession.normalizeMode(chosen));
        model.addAttribute("offerCustomer", failure != null && LoginSession.MODE_COACH.equals(failure.mode()));
        model.addAttribute("googleConfigured", googleConfigured);
        model.addAttribute("demo", properties.demo().enabled());
        return "login";
    }

    // The mode is picked before Google, so it is kept in the session across the redirect.
    @GetMapping("/login/start")
    public String start(@RequestParam(required = false) String mode, HttpServletRequest request) {
        if (!googleConfigured) {
            LoginSession.fail(
                    request,
                    "Login Google belum dikonfigurasi: isi GOOGLE_CLIENT_ID dan GOOGLE_CLIENT_SECRET.",
                    LoginSession.normalizeMode(mode));
            return "redirect:/login";
        }
        LoginSession.chooseMode(request, mode);
        return "redirect:/oauth2/authorization/google";
    }
}
