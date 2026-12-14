package com.coachbook.frontend.web;

import org.springframework.ui.Model;

// What every admin page needs in its model: the sidebar and which entry is current.
abstract class AdminSupport {

    protected static void page(Model model, String page) {
        model.addAttribute("menu", Menus.admin());
        model.addAttribute("page", page);
    }
}
