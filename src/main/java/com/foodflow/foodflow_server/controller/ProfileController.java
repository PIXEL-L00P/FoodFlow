package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.ProfileForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.NegativeMarkService;
import com.foodflow.foodflow_server.service.ProfileService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * "My profile" for every logged-in user: /profile.
 * (AccessInterceptor: not a role prefix, so any logged-in user; each user only ever sees and edits
 * THEIR OWN profile, because the id comes from the session, never from the address.)
 */
@Controller
public class ProfileController {

    private final ProfileService profileService;
    private final NegativeMarkService negativeMarkService;

    public ProfileController(ProfileService profileService, NegativeMarkService negativeMarkService) {
        this.profileService = profileService;
        this.negativeMarkService = negativeMarkService;
    }

    @GetMapping("/profile")
    public String profile(HttpSession session, Model model) {
        Long userId = currentUser(session).userId();
        model.addAttribute("form", profileService.getForm(userId));
        addInfo(model, userId);
        return "profile/profile";
    }

    /** The read-only facts + (providers and recipients only) "My negative marks". */
    private void addInfo(Model model, Long userId) {
        model.addAttribute("info", profileService.getInfo(userId));
        model.addAttribute("marks", negativeMarkService.hasMarks(userId) ? negativeMarkService.summaryFor(userId) : null);
    }

    @PostMapping("/profile")
    public String update(@Valid @ModelAttribute("form") ProfileForm form, BindingResult result,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        SessionUser user = currentUser(session);
        profileService.findProblems(user.userId(), form).forEach((field, message) -> {
            if (!result.hasFieldErrors(field)) {
                result.rejectValue(field, "required", message);
            }
        });
        if (result.hasErrors()) {
            addInfo(model, user.userId());
            return "profile/profile";
        }
        try {
            String newName = profileService.update(user.userId(), form);
            // The sidebar and top bar show the name from the session, so update it there too.
            session.setAttribute(SessionUser.SESSION_KEY, user.withFullName(newName));
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            addInfo(model, user.userId());
            return "profile/profile";
        }
        redirect.addFlashAttribute("success", "Your profile was saved.");
        return "redirect:/profile";
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
