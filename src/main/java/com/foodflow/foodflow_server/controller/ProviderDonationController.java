package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.DonationForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodType;
import com.foodflow.foodflow_server.model.QuantityUnit;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.DonationService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDateTime;

/**
 * The food provider's donation pages. Everything is under /provider/, so
 * AccessInterceptor lets only FOOD_PROVIDER accounts in; DonationService also checks that a
 * donation belongs to the logged-in provider (nobody can open or change someone else's).
 *
 *   GET  /provider/donations              -> "My donations" (history, newest first)
 *   GET  /provider/donations/new          -> empty "Post a donation" form
 *   POST /provider/donations              -> post it (the system decides the status)
 *   GET  /provider/donations/{id}/edit    -> the form filled with the saved values
 *   POST /provider/donations/{id}         -> save the changes (eligibility decided again)
 *   POST /provider/donations/{id}/cancel  -> cancel it (optional reason)
 */
@Controller
public class ProviderDonationController {

    private final DonationService donationService;

    public ProviderDonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    @GetMapping("/provider/donations")
    public String history(HttpSession session, Model model) {
        model.addAttribute("donations", donationService.history(me(session)));
        return "donation/my-donations";
    }

    @GetMapping("/provider/donations/new")
    public String newForm(Model model) {
        return formPage(model, new DonationForm(), null);
    }

    @PostMapping("/provider/donations")
    public String create(@Valid @ModelAttribute("form") DonationForm form, BindingResult result,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        if (!checkTimes(form, result)) {
            return formPage(model, form, null); // errors are shown next to the boxes; what was typed stays
        }
        try {
            DonationStatus status = donationService.create(me(session), form);
            addResultMessage(redirect, status, "posted");
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return formPage(model, form, null);
        }
        return "redirect:/provider/donations";
    }

    @GetMapping("/provider/donations/{id}/edit")
    public String editForm(@PathVariable Long id, HttpSession session, Model model, RedirectAttributes redirect) {
        try {
            return formPage(model, donationService.formFor(me(session), id), id);
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/provider/donations";
        }
    }

    @PostMapping("/provider/donations/{id}")
    public String update(@PathVariable Long id, @Valid @ModelAttribute("form") DonationForm form, BindingResult result,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        if (!checkTimes(form, result)) {
            return formPage(model, form, id);
        }
        try {
            DonationStatus status = donationService.update(me(session), id, form);
            addResultMessage(redirect, status, "updated");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/provider/donations";
    }

    @PostMapping("/provider/donations/{id}/cancel")
    public String cancel(@PathVariable Long id, @RequestParam(required = false) String reason,
                         HttpSession session, RedirectAttributes redirect) {
        try {
            donationService.cancel(me(session), id, reason);
            redirect.addFlashAttribute("success", "The donation was cancelled. Recipients can no longer see it.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/provider/donations";
    }

    // ---------- helpers ----------

    /**
     * Runs the time rules (DonationService) only when all time boxes are filled, and puts each message
     * next to its box (rejectValue). Returns true when the form has no errors at all.
     */
    private boolean checkTimes(DonationForm form, BindingResult result) {
        boolean timesFilled = form.getExpiryTime() != null && form.getPickupStartTime() != null
                && form.getPickupDeadline() != null;
        if (timesFilled) {
            donationService.findTimeProblems(form, LocalDateTime.now())
                    .forEach((field, message) -> result.rejectValue(field, "time", message));
        }
        return !result.hasErrors();
    }

    /** The same template for "Post" and "Edit"; donationId = null means a new donation. */
    private String formPage(Model model, DonationForm form, Long donationId) {
        model.addAttribute("form", form);
        model.addAttribute("donationId", donationId);
        model.addAttribute("foodTypes", FoodType.values());
        model.addAttribute("units", QuantityUnit.values());
        return "donation/donation-form";
    }

    /** A clear message about what the system decided (the reason is also in the history and notifications). */
    private void addResultMessage(RedirectAttributes redirect, DonationStatus status, String action) {
        switch (status) {
            case AVAILABLE -> redirect.addFlashAttribute("success",
                    "Your donation was " + action + " and is available: recipients can see and claim it now.");
            case NEEDS_REVIEW -> redirect.addFlashAttribute("info", "Your donation was " + action
                    + ". It expires soon, so an administrator checks it before recipients can see it.");
            case NOT_ELIGIBLE -> redirect.addFlashAttribute("error", "Your donation was " + action
                    + ", but it is NOT eligible: too little time is left before it expires. The reason is shown below.");
            default -> redirect.addFlashAttribute("error", "Your donation was " + action + " but has already expired.");
        }
    }

    private static Long me(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
