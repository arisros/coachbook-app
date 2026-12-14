package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.DashboardProcess;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

// Landing pages of the customer and coach areas; the full pages come with their own steps.
@Controller
public class AreaController {

    private final DashboardProcess dashboardProcess;

    public AreaController(DashboardProcess dashboardProcess) {
        this.dashboardProcess = dashboardProcess;
    }

    @GetMapping("/me/booking")
    public String customerHome(Model model) {
        addOwnBookings(model);
        return "me/booking";
    }

    @GetMapping("/coach/jadwal")
    public String coachHome(Model model) {
        model.addAttribute("menu", Menus.coach());
        model.addAttribute("page", "schedule");
        addOwnBookings(model);
        return "coach/jadwal";
    }

    private void addOwnBookings(Model model) {
        try {
            model.addAttribute("bookingCount", dashboardProcess.ownBookings());
        } catch (BackendException e) {
            model.addAttribute("backendError", e.getMessage());
        }
    }
}
