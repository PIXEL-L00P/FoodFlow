package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.AdminAccountService.Decision;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.DonationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * "Flagged donations".
 *
 *   GET  /admin/donations/flagged        -> every NEEDS_REVIEW donation, oldest first, with a decision form
 *   POST /admin/donations/flagged/{id}   -> Approve (-> available) or Reject (-> not eligible, reason required)
 *
 * Only administrators get here (AccessInterceptor).
 * The decision dropdown is the same as on "Flagged accounts", so both review pages work the same way.
 */
@Controller
public class AdminDonationController {

    private final DonationService donationService;

    public AdminDonationController(DonationService donationService) {
        this.donationService = donationService;
    }

    @GetMapping("/admin/donations/flagged")
    public String list(Model model) {
        model.addAttribute("donations", donationService.listFlagged());
        return "admin/flagged-donations";
    }

    @PostMapping("/admin/donations/flagged/{id}")
    public String decide(@PathVariable Long id,
                         @RequestParam(required = false) Decision decision,
                         @RequestParam(required = false) String reason,
                         HttpSession session, RedirectAttributes redirect) {
        Long adminId = ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
        try {
            donationService.reviewFlagged(adminId, id, decision, reason);
            redirect.addFlashAttribute("success", decision == Decision.APPROVE
                    ? "The donation was approved. Recipients can see and claim it now."
                    : "The donation was rejected. The provider was told your reason.");
        } catch (BusinessRuleException e) {
            // Back to the list with the message; the donation stays in the list if it is still waiting.
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/donations/flagged";
    }
}
