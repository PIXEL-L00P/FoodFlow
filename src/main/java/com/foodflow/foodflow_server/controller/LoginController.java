package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.LoginForm;
import com.foodflow.foodflow_server.dto.LoginRequest;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.dto.UserResponse;
import com.foodflow.foodflow_server.service.AuthService;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import jakarta.servlet.http.HttpServletRequest;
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
 * Login and logout, using an HTTP session (no full Spring Security).
 *
 * GET  /login  -> the login form
 * POST /login  -> check email + password with AuthService; on success remember the user in the session
 * POST /logout -> forget the user (a POST, not a link, so a page can't log you out just by loading an image)
 */
@Controller
public class LoginController {

    private final AuthService authService;

    public LoginController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping("/login")
    public String loginForm(HttpSession session, Model model) {
        if (session.getAttribute(SessionUser.SESSION_KEY) != null) {
            return "redirect:/dashboard"; // already logged in
        }
        model.addAttribute("form", new LoginForm());
        return "auth/login";
    }

    @PostMapping("/login")
    public String login(@Valid @ModelAttribute("form") LoginForm form, BindingResult result,
                        HttpServletRequest request, Model model) {
        if (result.hasErrors()) {
            return "auth/login";
        }

        UserResponse user;
        try {
            // AuthService checks: email exists, BCrypt password matches, account is ACTIVE.
            user = authService.login(new LoginRequest(form.getEmail(), form.getPassword()));
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage()); // e.g. "Invalid email or password"
            return "auth/login";
        }

        // Give the browser a NEW session id at login ("session fixation" protection): if someone
        // had planted a known session id before login, it becomes useless now.
        request.changeSessionId();
        request.getSession().setAttribute(SessionUser.SESSION_KEY, SessionUser.from(user));
        return "redirect:/dashboard";
    }

    @PostMapping("/logout")
    public String logout(HttpSession session, RedirectAttributes redirect) {
        session.invalidate(); // deletes everything the server remembered for this browser
        redirect.addFlashAttribute("info", "You have been logged out.");
        return "redirect:/";
    }
}
