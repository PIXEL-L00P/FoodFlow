package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.model.Role;
import com.foodflow.foodflow_server.service.AdminAccountService;
import com.foodflow.foodflow_server.service.DisputeService;
import com.foodflow.foodflow_server.service.DonationService;
import com.foodflow.foodflow_server.service.EligibilityRuleService;
import com.foodflow.foodflow_server.service.ProfileService;
import com.foodflow.foodflow_server.service.RatingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;


/**
 * The start page after login: /dashboard. Each role sees its own content (see dashboard.html).
 * Administrators also see how many accounts are waiting for review.
 * (AccessInterceptor already sends visitors who are not logged in to /login.)
 */
@Controller
public class DashboardController {

    private final AdminAccountService adminAccountService;
    private final EligibilityRuleService eligibilityRuleService;
    private final DonationService donationService;
    private final DisputeService disputeService;
    private final ProfileService profileService;
    private final RatingService ratingService;

    public DashboardController(AdminAccountService adminAccountService,
                               EligibilityRuleService eligibilityRuleService,
                               DonationService donationService, DisputeService disputeService,
                               ProfileService profileService, RatingService ratingService) {
        this.profileService = profileService;
        this.ratingService = ratingService;
        this.disputeService = disputeService;
        this.adminAccountService = adminAccountService;
        this.eligibilityRuleService = eligibilityRuleService;
        this.donationService = donationService;
    }

    @GetMapping("/dashboard")
    public String dashboard(HttpSession session, Model model) {
        SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        if (user == null) {
            return "redirect:/login";
        }
        if (user.role() == Role.ADMINISTRATOR) {
            model.addAttribute("pendingAccounts", adminAccountService.countPending());
            model.addAttribute("pendingDonations", donationService.countFlagged());
            model.addAttribute("openDisputes", disputeService.countOpen());
            model.addAttribute("minimumHours", eligibilityRuleService.getMinimumHours());
            model.addAttribute("reviewHours", eligibilityRuleService.getReviewHours());
        }
        // Providers and recipients also see the category they registered as, e.g. "Volunteer". It comes from
        // the same method as My profile, so both pages always use the same label.
        if (user.role() != Role.ADMINISTRATOR) {
            model.addAttribute("category", profileService.getInfo(user.userId()).typeLabel());
            model.addAttribute("toRate", ratingService.countToRate(user.userId())); // completed claims not rated yet
        }
        return "dashboard";
    }
}
