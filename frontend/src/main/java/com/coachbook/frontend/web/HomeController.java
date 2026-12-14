package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.CatalogProcess;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    private final CatalogProcess catalogProcess;

    public HomeController(CatalogProcess catalogProcess) {
        this.catalogProcess = catalogProcess;
    }

    @GetMapping("/")
    public String home(Model model) {
        try {
            model.addAttribute("sports", catalogProcess.sportCards());
        } catch (BackendException e) {
            model.addAttribute("sports", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "home";
    }
}
