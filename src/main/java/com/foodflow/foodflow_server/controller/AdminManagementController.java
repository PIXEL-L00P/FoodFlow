package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.NewAdminForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.AdminManagementService;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;


/**
 * The owner's "Administrators" page.
 *
 *   GET  /admin/admins                    -> the list + the "Add an administrator" form
 *   POST /admin/admins                    -> add one
 *   POST /admin/admins/{id}/deactivate    -> SUSPENDED (can't log in)
 *   POST /admin/admins/{id}/reactivate    -> ACTIVE again
 *
 * AccessInterceptor lets ONLY the supreme admin reach /admin/admins/** (other admins get "No access").
 * Deactivate and reactivate are POST buttons, not links: a link could be triggered just by loading a page.
 */
@Controller
public class AdminManagementController {

    private final AdminManagementService adminManagementService;

    public AdminManagementController(AdminManagementService adminManagementService) {
        this.adminManagementService = adminManagementService;
    }

    @GetMapping("/admin/admins")
    public String list(Model model, HttpSession session) {
        model.addAttribute("form", new NewAdminForm());
        return page(model, session);
    }

    @PostMapping("/admin/admins")
    public String add(@Valid @ModelAttribute("form") NewAdminForm form, BindingResult result,
                      HttpSession session, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return page(model, session);
        }
        try {
            adminManagementService.addAdmin(currentUserId(session), form);
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return page(model, session);
        }
        redirect.addFlashAttribute("success", "Administrator " + form.getFullName().trim()
                + " was added. Give them the temporary password; they must change it at their first login.");
        return "redirect:/admin/admins";
    }

    @PostMapping("/admin/admins/{id}/deactivate")
    public String deactivate(@PathVariable Long id, @RequestParam(required = false) String reason,
                             HttpSession session, RedirectAttributes redirect) {
        try {
            adminManagementService.deactivate(currentUserId(session), id, reason);
            redirect.addFlashAttribute("success", "The administrator was deactivated and can no longer log in.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/admins";
    }

    @PostMapping("/admin/admins/{id}/reactivate")
    public String reactivate(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            adminManagementService.reactivate(currentUserId(session), id);
            redirect.addFlashAttribute("success", "The administrator was reactivated and can log in again.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/admins";
    }

    private String page(Model model, HttpSession session) {
        Long me = currentUserId(session);
        model.addAttribute("meId", me);
        model.addAttribute("admins", adminManagementService.listAdmins());
        return "admin/admins";
    }

    private static Long currentUserId(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
