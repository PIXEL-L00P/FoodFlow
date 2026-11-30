package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Shows the public home page.
 *
 * Why @Controller and not @RestController:
 * - A @RestController method returns DATA (JSON) straight to the browser.
 * - A @Controller method returns the NAME of a page. Spring hands that name to
 *   Thymeleaf, which opens src/main/resources/templates/<name>.html, fills it in,
 *   and sends the finished HTML page back. Every FoodFlow page works this way.
 */
@Controller
public class HomeController {

    /**
     * @GetMapping("/") = "run this method when the browser opens http://localhost:8080/".
     * (GET is what a browser sends when you type a URL or click a link.)
     *
     * The home page is for visitors. Someone who is already logged in (their session has a
     * "currentUser") is sent on to their own dashboard, so the FoodFlow logo, which links to "/",
     * also opens the dashboard for them.
     *
     * @return "home" -> Thymeleaf renders templates/home.html
     */
    @GetMapping("/")
    public String home(HttpSession session) {
        if (session.getAttribute(SessionUser.SESSION_KEY) != null) {
            return "redirect:/dashboard";
        }
        return "home";
    }
}
