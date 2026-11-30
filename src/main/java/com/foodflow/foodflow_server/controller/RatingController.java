package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.RatingService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * Ratings for providers and recipients (any logged-in user by URL; RatingService checks that the user is a side of
 * the claim). The user id always comes from the session, never from the address.
 *   GET  /ratings                    -> "My ratings": claims to rate, ratings given, ratings received
 *   GET  /ratings/claims/{claimId}   -> the rating form (stars = radio buttons styled with CSS, no JavaScript)
 *   POST /ratings/claims/{claimId}   -> save it
 */
@Controller
public class RatingController {

    private final RatingService ratingService;

    public RatingController(RatingService ratingService) {
        this.ratingService = ratingService;
    }

    @GetMapping("/ratings")
    public String myRatings(HttpSession session, Model model) {
        Long userId = userId(session);
        model.addAttribute("toRate", ratingService.toRate(userId));
        model.addAttribute("given", ratingService.given(userId));
        model.addAttribute("received", ratingService.received(userId));
        return "rating/my-ratings";
    }

    @GetMapping("/ratings/claims/{claimId}")
    public String form(@PathVariable Long claimId, HttpSession session, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("claim", ratingService.canRate(userId(session), claimId));
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/ratings";
        }
        return "rating/rate-form";
    }

    @PostMapping("/ratings/claims/{claimId}")
    public String rate(@PathVariable Long claimId, @RequestParam(required = false) Integer stars,
                       HttpSession session, Model model, RedirectAttributes redirect) {
        Long userId = userId(session);
        try {
            ratingService.rate(userId, claimId, stars);
        } catch (BusinessRuleException e) {
            // Show the form again with the message (if the claim can still be rated).
            try {
                model.addAttribute("claim", ratingService.canRate(userId, claimId));
            } catch (BusinessRuleException gone) {
                redirect.addFlashAttribute("error", gone.getMessage());
                return "redirect:/ratings";
            }
            model.addAttribute("error", e.getMessage());
            model.addAttribute("stars", stars);
            return "rating/rate-form";
        }
        redirect.addFlashAttribute("success", "Thank you, your rating was saved.");
        return "redirect:/ratings";
    }

    private static Long userId(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
