package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.Role;
import com.foodflow.foodflow_server.service.AdminUserService;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.util.UriComponentsBuilder;

/**
 * The admin's "User accounts" page. Every URL starts with /admin/, so only
 * administrators reach it (AccessInterceptor).
 *
 *   GET  /admin/users?role=...&status=...   -> the list, with optional filters (a GET form = filters in the URL)
 *   POST /admin/users/{id}/suspend          -> SUSPENDED, reason required
 *   POST /admin/users/{id}/activate         -> ACTIVE again
 * After an action we redirect back to the same filtered list.
 */
@Controller
public class AdminUserController {

    private final AdminUserService adminUserService;

    public AdminUserController(AdminUserService adminUserService) {
        this.adminUserService = adminUserService;
    }

    @GetMapping("/admin/users")
    public String list(@RequestParam(required = false) Role role,
                       @RequestParam(required = false) AccountStatus status, Model model) {
        model.addAttribute("users", adminUserService.listUsers(role, status));
        model.addAttribute("role", role);
        model.addAttribute("status", status);
        model.addAttribute("statuses", AccountStatus.values());
        // The address of this exact filtered list, so the action buttons can come back to it.
        model.addAttribute("backUrl", UriComponentsBuilder.fromPath("/admin/users")
                .queryParamIfPresent("role", java.util.Optional.ofNullable(role))
                .queryParamIfPresent("status", java.util.Optional.ofNullable(status))
                .build().toUriString());
        return "admin/users";
    }

    @PostMapping("/admin/users/{id}/suspend")
    public String suspend(@PathVariable Long id, @RequestParam(required = false) String reason,
                          @RequestParam(required = false) String back,
                          HttpSession session, RedirectAttributes redirect) {
        try {
            adminUserService.suspend(adminId(session), id, reason);
            redirect.addFlashAttribute("success", "The account was suspended. The user will see your reason at login.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return backTo(back);
    }

    @PostMapping("/admin/users/{id}/activate")
    public String activate(@PathVariable Long id, @RequestParam(required = false) String back,
                           HttpSession session, RedirectAttributes redirect) {
        try {
            adminUserService.activate(adminId(session), id);
            redirect.addFlashAttribute("success", "The account is active again. The user can log in.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return backTo(back);
    }

    /** Returns to the filtered list; only our own /admin/users addresses are accepted (no open redirect). */
    private static String backTo(String back) {
        return (back != null && back.startsWith("/admin/users")) ? "redirect:" + back : "redirect:/admin/users";
    }

    private static Long adminId(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
