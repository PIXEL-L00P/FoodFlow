package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.ChangePasswordForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.AuthService;
import com.foodflow.foodflow_server.service.BusinessRuleException;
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
 * /change-password for every logged-in user.
 * Also the FORCED change: while the session says mustChangePassword, AccessInterceptor sends
 * the user here from every other page, until the temporary password is replaced.
 */
@Controller
public class PasswordController {

    private final AuthService authService;

    public PasswordController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/change-password")
    public String form(Model model) {
        model.addAttribute("form", new ChangePasswordForm());
        return "auth/change-password";
    }

    @PostMapping("/change-password")
    public String change(@Valid @ModelAttribute("form") ChangePasswordForm form, BindingResult result,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        if (!form.passwordsMatch()) {
            result.rejectValue("confirmPassword", "mismatch", "Passwords do not match");
        }
        if (result.hasErrors()) {
            return "auth/change-password";
        }

        // AccessInterceptor already guarantees someone is logged in on this page.
        SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        try {
            authService.changePassword(user.userId(), form.getCurrentPassword(), form.getNewPassword());
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return "auth/change-password";
        }

        // Update the session too, so the forced-change redirect stops immediately.
        session.setAttribute(SessionUser.SESSION_KEY, user.withPasswordChanged());
        redirect.addFlashAttribute("success", "Your password has been changed.");
        return "redirect:/dashboard";
    }
}
