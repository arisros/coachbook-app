package com.coachbook.frontend.web;

import com.coachbook.frontend.backend.BackendException;
import com.coachbook.frontend.process.CatalogProcess;
import java.util.List;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

// The public package catalog: open to visitors, booking needs a customer login.
@Controller
public class CatalogController {

    private final CatalogProcess catalogProcess;

    public CatalogController(CatalogProcess catalogProcess) {
        this.catalogProcess = catalogProcess;
    }

    @GetMapping("/paket")
    public String packages(
            @RequestParam(required = false) String sport,
            @RequestParam(required = false) String city,
            @RequestParam(required = false) String sort,
            Model model) {
        model.addAttribute("page", "packages");
        model.addAttribute("sport", sport);
        model.addAttribute("city", city);
        model.addAttribute("sort", sort == null ? "harga" : sort);
        try {
            var packages = catalogProcess.packages(sport, city, sort);
            model.addAttribute("packages", packages);
            model.addAttribute("cities", catalogProcess.cities());
            model.addAttribute(
                    "venueCount",
                    packages.stream().map(p -> p.venue().venueId()).distinct().count());
        } catch (BackendException e) {
            model.addAttribute("packages", List.of());
            model.addAttribute("cities", List.of());
            model.addAttribute("venueCount", 0);
            model.addAttribute("backendError", e.getMessage());
        }
        return "paket";
    }
}
