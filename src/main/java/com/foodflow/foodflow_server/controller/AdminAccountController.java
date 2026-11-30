package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.service.AdminAccountService;
import com.foodflow.foodflow_server.service.AdminAccountService.Decision;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.DocumentStorageService;
import jakarta.servlet.http.HttpSession;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.MediaTypeFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The administrator's "Flagged accounts" pages.
 *
 *   GET  /admin/accounts/flagged             -> list of accounts waiting for review
 *   GET  /admin/accounts/flagged/{id}        -> one account: all details + the Approve/Reject form
 *   POST /admin/accounts/flagged/{id}        -> the decision
 *   GET  /admin/accounts/{id}/document       -> opens the uploaded document in the browser
 *
 * Every URL starts with /admin/, so AccessInterceptor already lets ONLY administrators in.
 */
@Controller
public class AdminAccountController {

    private final AdminAccountService adminAccountService;
    private final DocumentStorageService documentStorage;

    public AdminAccountController(AdminAccountService adminAccountService, DocumentStorageService documentStorage) {
        this.adminAccountService = adminAccountService;
        this.documentStorage = documentStorage;
    }

    @GetMapping("/admin/accounts/flagged")
    public String list(Model model) {
        model.addAttribute("accounts", adminAccountService.listPending());
        return "admin/flagged-accounts";
    }

    @GetMapping("/admin/accounts/flagged/{id}")
    public String review(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("account", adminAccountService.getPending(id));
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage()); // e.g. "already reviewed"
            return "redirect:/admin/accounts/flagged";
        }
        model.addAttribute("decisions", Decision.values());
        return "admin/review-account";
    }

    /**
     * @param decision the dropdown (APPROVE / REJECT); Spring turns the text into the enum
     * @param reason   the text box; required for REJECT (checked in the service)
     */
    @PostMapping("/admin/accounts/flagged/{id}")
    public String decide(@PathVariable Long id,
                         @RequestParam(required = false) Decision decision,
                         @RequestParam(required = false) String reason,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        SessionUser admin = (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
        try {
            adminAccountService.review(admin.userId(), id, decision, reason);
        } catch (BusinessRuleException e) {
            // Show the same review page again, with the message and what the admin chose/typed.
            try {
                model.addAttribute("account", adminAccountService.getPending(id));
            } catch (BusinessRuleException alreadyReviewed) {
                redirect.addFlashAttribute("error", alreadyReviewed.getMessage());
                return "redirect:/admin/accounts/flagged";
            }
            model.addAttribute("decisions", Decision.values());
            model.addAttribute("error", e.getMessage());
            model.addAttribute("chosenDecision", decision);
            model.addAttribute("typedReason", reason);
            return "admin/review-account";
        }
        redirect.addFlashAttribute("success", decision == Decision.APPROVE
                ? "The account was approved. The user can log in now."
                : "The account was rejected. The user will see your reason when trying to log in.");
        return "redirect:/admin/accounts/flagged";
    }

    /**
     * Sends the uploaded file to the browser. ResponseEntity lets us set the headers ourselves:
     *   Content-Type        -> application/pdf, image/png, ... (so the browser knows how to show it)
     *   Content-Disposition -> "inline": open it in the browser tab instead of downloading it
     */
    @GetMapping("/admin/accounts/{id}/document")
    public ResponseEntity<Resource> document(@PathVariable Long id) {
        StoredDocument doc;
        try {
            doc = adminAccountService.findDocument(id);
        } catch (BusinessRuleException e) {
            return ResponseEntity.notFound().build();
        }
        Path file = documentStorage.resolve(doc.path());
        if (!Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        MediaType type = MediaTypeFactory.getMediaType(file.getFileName().toString())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        String name = doc.originalName() == null ? file.getFileName().toString() : doc.originalName();
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION, ContentDisposition.inline().filename(name, StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(file));
    }
}
