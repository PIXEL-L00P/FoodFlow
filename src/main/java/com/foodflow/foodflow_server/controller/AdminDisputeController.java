package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.DisputeService;
import com.foodflow.foodflow_server.service.DisputeService.MarkChoice;
import com.foodflow.foodflow_server.service.DocumentStorageService;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.io.Resource;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The administrator's dispute pages. Under /admin/disputes, so AccessInterceptor only lets admins
 * with "Resolve disputes" (and the supreme admin) in.
 *
 *   GET  /admin/disputes               -> open disputes (oldest first) + the last resolved ones
 *   GET  /admin/disputes/{id}          -> one case: the dispute, the claim timeline, both sides (to phone them)
 *   POST /admin/disputes/{id}/resolve  -> resolution notes (required) + optionally add/remove one mark
 *   GET  /admin/disputes/{id}/photo    -> the photo
 */
@Controller
public class AdminDisputeController {

    private final DisputeService disputeService;
    private final DocumentStorageService storage;

    public AdminDisputeController(DisputeService disputeService, DocumentStorageService storage) {
        this.disputeService = disputeService;
        this.storage = storage;
    }

    @GetMapping("/admin/disputes")
    public String list(Model model) {
        model.addAttribute("open", disputeService.listOpen());
        model.addAttribute("resolved", disputeService.listResolved());
        return "admin/disputes";
    }

    @GetMapping("/admin/disputes/{id}")
    public String show(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("c", disputeService.getCase(id));
            return "admin/dispute-case";
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/disputes";
        }
    }

    /** mark = NONE / REPORTER_ADD / REPORTER_REMOVE / OTHER_ADD / OTHER_REMOVE (the dropdown). */
    @PostMapping("/admin/disputes/{id}/resolve")
    public String resolve(@PathVariable Long id, @RequestParam(required = false) String notes,
                          @RequestParam(required = false) MarkChoice mark,
                          HttpSession session, RedirectAttributes redirect) {
        Long adminId = ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
        try {
            disputeService.resolve(adminId, id, notes, mark);
            redirect.addFlashAttribute("success", "The dispute was resolved. Both sides were told your decision.");
            return "redirect:/admin/disputes";
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/admin/disputes/" + id;
        }
    }

    @GetMapping("/admin/disputes/{id}/photo")
    public ResponseEntity<Resource> photo(@PathVariable Long id) {
        try {
            return FileResponses.inline(storage, disputeService.photoForAdmin(id));
        } catch (BusinessRuleException e) {
            return ResponseEntity.notFound().build();
        }
    }
}
