package com.coachbook.frontend.web;

import com.coachbook.frontend.security.CoachbookPrincipal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

// Values every template needs: who is logged in, the top navigation and today's date.
@ControllerAdvice
public class PageAdvice {

    private static final DateTimeFormatter LONG_DATE =
            DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID"));

    private final Clock clock;

    public PageAdvice(Clock clock) {
        this.clock = clock;
    }

    @ModelAttribute("me")
    public CoachbookPrincipal me(Authentication authentication) {
        return authentication != null && authentication.getPrincipal() instanceof CoachbookPrincipal user ? user : null;
    }

    @ModelAttribute("topMenu")
    public List<Menus.Item> topMenu() {
        return Menus.topbar();
    }

    @ModelAttribute("today")
    public String today() {
        return LocalDate.now(clock).format(LONG_DATE);
    }
}
