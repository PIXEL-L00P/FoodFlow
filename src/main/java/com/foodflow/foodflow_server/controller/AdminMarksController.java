package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.NegativeMarkService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * An administrator's view of one account's negative marks.
 *
 *   GET  /admin/users/{id}/marks          -> total, the counters, the record of events
 *   POST /admin/users/{id}/marks          -> add or remove ONE mark (action = add / remove, reason required)
 *
 * Under /admin/users, so AccessInterceptor only lets admins with "Manage users and negative marks"
 * (and the supreme admin) in. Admins never change claim or donation statuses here, only the marks.
 */
@Controller
public class AdminMarksController {

    private final NegativeMarkService negativeMarkService;

    public AdminMarksController(NegativeMarkService negativeMarkService) {
        this.negativeMarkService = negativeMarkService;
    }

    @GetMapping("/admin/users/{id}/marks")
    public String show(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("summary", negativeMarkService.summaryFor(id));
            model.addAttribute("history", negativeMarkService.history(id));
            model.addAttribute("userId", id);
            return "admin/user-marks";
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/users";
        }
    }

    /** action = "add" or "remove" (the two buttons of the form send different values). */
    @PostMapping("/admin/users/{id}/marks")
    public String adjust(@PathVariable Long id, @RequestParam String action,
                         @RequestParam(required = false) String reason,
                         HttpSession session, RedirectAttributes redirect) {
        Long adminId = ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
        try {
            boolean add = "add".equals(action);
            negativeMarkService.adjust(adminId, id, add, reason);
            redirect.addFlashAttribute("success", add ? "One negative mark was added. The user was told your reason."
                    : "One negative mark was removed. The user was told your reason.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/users/" + id + "/marks";
    }
}
