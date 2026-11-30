package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ClaimService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The provider's "Claims to review" page: /provider/claims.
 * AccessInterceptor: "/provider/**" is for food providers only. Whose claims are shown always
 * comes from the session; ClaimService also checks that a claim belongs to this provider.
 */
@Controller
public class ProviderClaimController {

    private final ClaimService claimService;

    public ProviderClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/provider/claims")
    public String claimsToReview(HttpSession session, Model model) {
        Long providerId = currentUser(session).userId();
        model.addAttribute("claims", claimService.listPendingForProvider(providerId));
        // Approved claims, so the provider can open the claim page and see the recipient's phone.
        model.addAttribute("approved", claimService.listApprovedForProvider(providerId));
        return "claim/provider-claims";
    }

    @PostMapping("/provider/claims/{id}/approve")
    public String approve(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            claimService.approve(currentUser(session).userId(), id);
            redirect.addFlashAttribute("success", "The claim was approved. The organization has been notified.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        // Post-redirect-get: refreshing the page does not repeat the decision.
        return "redirect:/provider/claims";
    }

    /** The reason comes from the text box next to the buttons; the service refuses an empty one. */
    @PostMapping("/provider/claims/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String reason,
                         HttpSession session, RedirectAttributes redirect) {
        try {
            claimService.reject(currentUser(session).userId(), id, reason);
            redirect.addFlashAttribute("success", "The claim was rejected. The organization has been notified.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/provider/claims";
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
