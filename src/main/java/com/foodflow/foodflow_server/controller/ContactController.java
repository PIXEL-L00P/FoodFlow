package com.foodflow.foodflow_server.controller;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * "Contact us": the one place that says how to reach the FoodFlow administrators.
 * Before this page, the suspended-login message said "contact the FoodFlow administrators" but gave no way to do it.
 *
 * PUBLIC (AccessInterceptor): a suspended or rejected user can't log in, so they must be able to read it logged out.
 * It only SHOWS an email address (a normal mailto link opens the visitor's own email program); there is no
 * contact form or chat.
 *
 * The address comes from application.properties (foodflow.contact.email), which by default is a placeholder
 * (support@foodflow.example); FOODFLOW_CONTACT_EMAIL replaces it. No real address is typed into the code,
 * and a personal address is never shown. Without the setting the page says the address is not set up yet.
 */
@Controller
public class ContactController {

    private final String contactEmail;

    // @Value reads one setting; the part after ":" is the default (empty) when it is not set at all.
    public ContactController(@Value("${foodflow.contact.email:}") String contactEmail) {
        this.contactEmail = contactEmail == null ? "" : contactEmail.trim();
    }

    @GetMapping("/contact")
    public String contact(Model model) {
        model.addAttribute("contactEmail", contactEmail.isEmpty() ? null : contactEmail);
        return "contact";
    }

    /**
     * "About FoodFlow" (public): its own page, because the home page "/" sends logged-in users to their dashboard,
     * so a footer link to "/" would show them nothing about FoodFlow. Only fixed text, no data.
     */
    @GetMapping("/about")
    public String about() {
        return "about";
    }
}
