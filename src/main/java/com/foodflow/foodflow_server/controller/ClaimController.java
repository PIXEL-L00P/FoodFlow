package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.ClaimForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ClaimService;
import com.foodflow.foodflow_server.service.SearchService;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The claim form: /donations/{id}/claim.
 * Protected by AccessInterceptor: "/donations/**" is for recipient organizations only.
 * The recipient's id always comes from the session, never from the form (nobody can claim "as" someone else).
 */
@Controller
public class ClaimController {

    private final ClaimService claimService;
    private final SearchService searchService;

    public ClaimController(ClaimService claimService, SearchService searchService) {
        this.claimService = claimService;
        this.searchService = searchService;
    }

    @GetMapping("/donations/{id}/claim")
    public String form(@PathVariable Long id, Model model) {
        model.addAttribute("form", new ClaimForm());
        return showForm(id, model);
    }

    @PostMapping("/donations/{id}/claim")
    public String submit(@PathVariable Long id, @ModelAttribute("form") ClaimForm form, BindingResult result,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        // A text that is not a date (typeMismatch) is already in "result"; add the rule problems too.
        Map<String, String> problems = claimService.findProblems(id, form);
        problems.forEach((field, message) -> {
            if (!result.hasFieldErrors(field)) {
                result.rejectValue(field, "invalid", message);
            }
        });
        if (result.hasErrors()) {
            return showForm(id, model);
        }
        try {
            SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
            claimService.submit(user.userId(), id, form);
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return showForm(id, model);
        }
        // Post-redirect-get: refreshing the page does not send the claim twice.
        redirect.addFlashAttribute("success",
                "Your claim was sent. The provider will review it and you will be told the result.");
        return "redirect:/recipient/claims";
    }

    /** Fills the page data and picks the template. A missing/hidden donation = 404. */
    private String showForm(Long id, Model model) {
        model.addAttribute("donation", searchService.findVisibleDetails(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        // If the donation is held by another claim, the page explains it instead of showing the form.
        claimService.blockedReason(id).ifPresent(reason -> model.addAttribute("blocked", reason));
        return "claim/claim-form";
    }
}
