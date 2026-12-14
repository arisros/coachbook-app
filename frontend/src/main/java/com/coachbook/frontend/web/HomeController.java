package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.CatalogProcess;
import com.coachbook.frontend.process.NearestProcess;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class HomeController {

    static final int COACH_PREVIEW_COUNT = 3;

    private final CatalogProcess catalogProcess;
    private final NearestProcess nearestProcess;

    public HomeController(CatalogProcess catalogProcess, NearestProcess nearestProcess) {
        this.catalogProcess = catalogProcess;
        this.nearestProcess = nearestProcess;
    }

    @GetMapping("/")
    public String home(Model model) {
        try {
            model.addAttribute("sports", catalogProcess.sportCards());
            model.addAttribute(
                    "rows",
                    nearestProcess.available(null).rows().stream()
                            .limit(COACH_PREVIEW_COUNT)
                            .toList());
        } catch (BackendException e) {
            model.addAttribute("sports", List.of());
            model.addAttribute("rows", List.of());
            model.addAttribute("backendError", e.getMessage());
        }
        return "home";
    }
}
