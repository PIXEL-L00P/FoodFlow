package com.foodflow.foodflow_server.config;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.Role;
import com.foodflow.foodflow_server.repository.UserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

/**
 * PAGE PROTECTION BY ROLE: one "door guard" for the whole website.
 *
 * An interceptor runs BEFORE every controller method (registered in WebConfig). It looks at the
 * URL and the logged-in user in the session and decides:
 *   - public page            -> let anyone through
 *   - not logged in          -> redirect to /login
 *   - must change password   -> redirect to /change-password (forced change at first login)
 *   - wrong role             -> show the "no access" page (HTTP 403 Forbidden)
 *   - otherwise              -> let the request reach the controller
 *
 * Why one central class instead of checks in every controller?
 * New pages are protected automatically just by their URL (e.g. everything under /admin/),
 * so nobody can forget the check.
 *
 * URL rules:
 *   /admin/admins/**                  -> supreme admin only
 *   /admin/** other pages             -> ADMINISTRATOR
 *   /provider/**                      -> FOOD_PROVIDER
 *   /recipient/**, /donations/**      -> RECIPIENT_ORGANIZATION
 *   every other non-public page       -> any logged-in user (dashboard, profile, notifications, ...)
 */
@Component
public class AccessInterceptor implements HandlerInterceptor {

    private final UserRepository userRepository;

    public AccessInterceptor(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String path = request.getRequestURI().substring(request.getContextPath().length());

        if (isPublic(path)) {
            return true; // true = "continue to the controller"
        }

        HttpSession session = request.getSession(false); // false = don't create a session just to look
        SessionUser user = (session == null) ? null : (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);

        if (user == null) {
            response.sendRedirect(request.getContextPath() + "/login");
            return false; // false = stop here, the controller is NOT called
        }

        // Still allowed to be logged in? If an admin suspended this account (or the owner deactivated
        // this admin) AFTER they logged in, the session alone wouldn't know. So we ask the database
        // for the current status (one tiny query) and log them out if it isn't ACTIVE any more.
        AccountStatus status = userRepository.findAccountStatusById(user.userId()).orElse(null);
        if (status != AccountStatus.ACTIVE) {
            session.invalidate();
            response.sendRedirect(request.getContextPath() + "/login");
            return false;
        }

        // Forced password change: only the change-password page and logout are allowed.
        if (user.mustChangePassword() && !path.equals("/change-password") && !path.equals("/logout")) {
            response.sendRedirect(request.getContextPath() + "/change-password");
            return false;
        }

        if (!hasAccess(user, path)) {
            // 403 Forbidden: logged in, but not allowed here. Spring then shows templates/error/403.html.
            response.sendError(HttpServletResponse.SC_FORBIDDEN);
            return false;
        }
        return true;
    }

    /** Pages anyone may open without logging in. */
    private boolean isPublic(String path) {
        return path.equals("/")
                || path.equals("/login")
                || path.equals("/setup")
                || path.equals("/register") || path.startsWith("/register/")
                // The rules must be readable BEFORE registering (the register form links to them).
                || path.equals("/rules") || path.startsWith("/rules/")
                // "Contact us": a suspended or rejected user can't log in, but must still find how to reach us.
                || path.equals("/contact")
                // "About FoodFlow": plain information, for visitors and logged-in users alike.
                || path.equals("/about")
                || path.startsWith("/css/")
                || path.startsWith("/error");
    }

    private boolean hasAccess(SessionUser user, String path) {
        if (path.startsWith("/admin/")) {
            if (user.role() != Role.ADMINISTRATOR) {
                return false;
            }
            if (path.equals("/admin/admins") || path.startsWith("/admin/admins/")) {
                return user.isOwner(); // managing administrators: supreme admin only
            }
            return true; // every other admin page: any administrator
        }
        if (path.startsWith("/provider/")) {
            return user.role() == Role.FOOD_PROVIDER;
        }
        if (path.startsWith("/recipient/") || path.equals("/donations") || path.startsWith("/donations/")) {
            return user.role() == Role.RECIPIENT_ORGANIZATION;
        }
        return true; // any logged-in user
    }
}
