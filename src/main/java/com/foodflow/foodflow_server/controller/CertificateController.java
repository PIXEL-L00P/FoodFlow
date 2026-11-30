package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.CertificateService;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * "My certificates" for food providers. Under /provider/, so only FOOD_PROVIDER
 * accounts get in (AccessInterceptor); CertificateService also checks the certificate is their own.
 *
 *   GET /provider/certificates        -> list, newest first
 *   GET /provider/certificates/{id}   -> one certificate as a printable page (Ctrl + P -> Save as PDF)
 *
 * There is no "request a certificate" button on purpose: the system issues them (business rule).
 */
@Controller
public class CertificateController {

    private final CertificateService certificateService;

    public CertificateController(CertificateService certificateService) {
        this.certificateService = certificateService;
    }

    @GetMapping("/provider/certificates")
    public String list(HttpSession session, Model model) {
        model.addAttribute("certificates", certificateService.listFor(me(session)));
        return "certificate/my-certificates";
    }

    @GetMapping("/provider/certificates/{id}")
    public String show(@PathVariable Long id, HttpSession session, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("c", certificateService.getOwn(me(session), id));
            return "certificate/certificate";
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/provider/certificates";
        }
    }

    private static Long me(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
