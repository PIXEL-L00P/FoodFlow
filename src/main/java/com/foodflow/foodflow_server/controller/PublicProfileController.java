package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.PublicProfileService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

/**
 * /profiles/{id}: a provider's or recipient's public profile.
 * AccessInterceptor: not a role prefix, so any LOGGED-IN user may open it; visitors go to the login page.
 * People reach it by clicking a name (see fragments/profile-link.html); there is no page listing everyone.
 */
@Controller
public class PublicProfileController {

    private final PublicProfileService publicProfileService;

    public PublicProfileController(PublicProfileService publicProfileService) {
        this.publicProfileService = publicProfileService;
    }

    @GetMapping("/profiles/{id}")
    public String show(@PathVariable Long id, HttpSession session, Model model) {
        SessionUser viewer = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        // No profile (admin, unknown id, not active) -> the normal "page not found" page.
        model.addAttribute("profile", publicProfileService.find(id, viewer.userId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND)));
        return "profile/public-profile";
    }
}
