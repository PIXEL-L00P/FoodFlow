package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ClaimService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.server.ResponseStatusException;

/**
 * One claim's page: /claims/{id}. Both the recipient and the provider of the claim open it.
 * AccessInterceptor: this URL has no role prefix, so any logged-in user passes; ClaimService.getDetails
 * then allows only the two parties of THIS claim (anyone else gets the 404 page).
 */
@Controller
public class ClaimPageController {

    private final ClaimService claimService;

    public ClaimPageController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/claims/{id}")
    public String claimPage(@PathVariable Long id, HttpSession session, Model model) {
        SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        try {
            model.addAttribute("claim", claimService.getDetails(user.userId(), id));
        } catch (BusinessRuleException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        return "claim/claim-page";
    }

    /**
     * The provider's "Cancel the donation" button on an approved claim. The reason is REQUIRED; ClaimService
     * and DonationService check it (and that it is this provider's own claim) and give a clear message if not.
     */
    @PostMapping("/claims/{id}/cancel-by-provider")
    public String cancelByProvider(@PathVariable Long id, @RequestParam(required = false) String reason,
                                   HttpSession session, RedirectAttributes redirect) {
        SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        try {
            claimService.cancelByProvider(user.userId(), id, reason);
            redirect.addFlashAttribute("success", "The donation was cancelled and the organization was told why.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/claims/" + id;
    }

    /**
     * "Confirm pickup" button (a POST: it changes data). BOTH sides of the claim have it; ClaimService checks
     * who you are, the status, the 24-hour window and that you have not confirmed already.
     */
    @PostMapping("/claims/{id}/confirm-pickup")
    public String confirmPickup(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        try {
            claimService.confirmPickup(user.userId(), id);
            redirect.addFlashAttribute("success", "Thank you, your pickup confirmation was saved.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/claims/" + id;
    }
}
