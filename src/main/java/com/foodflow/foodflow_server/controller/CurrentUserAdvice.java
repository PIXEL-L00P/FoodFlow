package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.NotificationService;
import jakarta.servlet.http.HttpSession;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ModelAttribute;

/**
 * Makes "currentUser" and the unread notification count available to EVERY page.
 *
 * @ControllerAdvice = code that runs for all controllers. The @ModelAttribute methods below run
 * before each page is built and add their result to the page's model.
 * - currentUser: the logged-in user (or null). That's how the shared sidebar and top bar in layout.html
 *   know whether to show "Log in / Register" or the user's name, role menu and "Log out".
 */
@ControllerAdvice
public class CurrentUserAdvice {

    private final NotificationService notificationService;

    public CurrentUserAdvice(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    @ModelAttribute("currentUser")
    public SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }

    /** The number next to "Notifications" in the sidebar (0 for visitors). One small COUNT query per page. */
    @ModelAttribute("unreadNotifications")
    public long unreadNotifications(HttpSession session) {
        SessionUser user = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        return user == null ? 0 : notificationService.countUnread(user.userId());
    }
}
