package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SetupForm;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.SetupService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The first-run owner setup page: /setup
 *
 * GET  /setup -> show the empty form (or send visitors away if setup is already done)
 * POST /setup -> the form was submitted: validate, create the owner, or show the errors
 */
@Controller
public class SetupController {

    private final SetupService setupService;

    public SetupController(SetupService setupService) {
        this.setupService = setupService;
    }

    @GetMapping("/setup")
    public String showForm(Model model, RedirectAttributes redirect) {
        if (setupService.isSetupComplete()) {
            // Locked: once an administrator exists, nobody can create another owner here.
            redirect.addFlashAttribute("info", "Setup is already complete.");
            return "redirect:/";
        }
        model.addAttribute("form", new SetupForm()); // empty form object for th:object
        return "auth/setup";
    }

    /**
     * @Valid @ModelAttribute("form") SetupForm form:
     *   Spring fills a SetupForm from the submitted inputs (matching names), then checks its
     *   annotations (@NotBlank, @Email, ...).
     * BindingResult result:
     *   holds every problem found. It must come RIGHT AFTER the form parameter; then Spring
     *   lets us handle the errors ourselves instead of showing an error page.
     */
    @PostMapping("/setup")
    public String createOwner(@Valid @ModelAttribute("form") SetupForm form, BindingResult result,
                              Model model, RedirectAttributes redirect) {
        if (!form.passwordsMatch()) {
            // Attach an extra error to the confirmPassword field, shown next to that input.
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match");
        }
        if (result.hasErrors()) {
            // Show the same page again. The form object still holds what the user typed,
            // so th:field refills every input (except passwords, which we never send back).
            return "auth/setup";
        }

        try {
            setupService.createOwner(form);
        } catch (BusinessRuleException e) {
            // A rule broke (email taken, setup already done): show the message at the top.
            model.addAttribute("error", e.getMessage());
            return "auth/setup";
        }

        // Post/Redirect/Get: after a successful POST we REDIRECT, so pressing F5 on the next
        // page doesn't submit the form a second time. A "flash" attribute survives exactly one
        // redirect, which is how the message reaches the home page.
        redirect.addFlashAttribute("success",
                "Supreme admin account created. The setup page is now locked. You can log in with your email and password.");
        return "redirect:/";
    }
}
