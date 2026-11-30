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
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The recipient's "My claims" page: /recipient/claims.
 * AccessInterceptor: "/recipient/**" is for recipient organizations only.
 * Whose claims are shown always comes from the session, never from the address.
 */
@Controller
public class RecipientClaimController {

    private final ClaimService claimService;

    public RecipientClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @GetMapping("/recipient/claims")
    public String myClaims(HttpSession session, Model model) {
        model.addAttribute("claims", claimService.listForRecipient(currentUser(session).userId()));
        return "claim/my-claims";
    }

    /**
     * Cancel button. It is a POST (a form button), not a link, because it changes data: a link can be
     * opened by accident (a browser may pre-load links), a POST only happens when the button is pressed.
     */
    @PostMapping("/recipient/claims/{id}/cancel")
    public String cancel(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            claimService.cancelByRecipient(currentUser(session).userId(), id);
            redirect.addFlashAttribute("success", "Your claim was cancelled.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/recipient/claims";
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
