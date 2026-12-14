package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.DashboardProcess;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class AdminController {

    private final DashboardProcess dashboardProcess;

    public AdminController(DashboardProcess dashboardProcess) {
        this.dashboardProcess = dashboardProcess;
    }

    @GetMapping("/admin")
    public String dashboard(Model model) {
        model.addAttribute("menu", Menus.admin());
        model.addAttribute("page", "dashboard");
        try {
            model.addAttribute("counters", dashboardProcess.adminCounters());
        } catch (BackendException e) {
            model.addAttribute("backendError", e.getMessage());
        }
        return "admin/dashboard";
    }
}
