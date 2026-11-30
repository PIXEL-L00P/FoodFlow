package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The notifications page, for every logged-in user (AccessInterceptor: any logged-in user).
 *
 *   GET  /notifications              -> my notifications, newest first (unread ones highlighted)
 *   POST /notifications/{id}/read    -> mark one as read
 *   POST /notifications/read-all     -> mark all as read
 *
 * "Mark as read" is a POST button, not a link, because it CHANGES data (a link could be opened by
 * accident or by the browser preloading it).
 */
@Controller
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @GetMapping("/notifications")
    public String list(HttpSession session, Model model) {
        model.addAttribute("notifications", notificationService.listFor(me(session)));
        return "notifications/notifications";
    }

    @PostMapping("/notifications/{id}/read")
    public String markRead(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            notificationService.markRead(me(session), id);
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/notifications";
    }

    @PostMapping("/notifications/read-all")
    public String markAllRead(HttpSession session, RedirectAttributes redirect) {
        int count = notificationService.markAllRead(me(session));
        redirect.addFlashAttribute("success", count == 0 ? "Nothing new to mark." : "All notifications are marked as read.");
        return "redirect:/notifications";
    }

    private static Long me(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
