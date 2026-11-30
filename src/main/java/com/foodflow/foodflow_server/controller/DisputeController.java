package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.DisputeService;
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
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The dispute pages for the two sides of a claim. Any logged-in user may open /disputes
 * (AccessInterceptor), but DisputeService only shows a dispute to its two sides.
 *
 *   GET  /disputes                -> "My disputes" (reported by me or about me)
 *   GET  /disputes/new?claimId=   -> report a problem (claimId pre-selects the claim, e.g. from a claim page)
 *   POST /disputes                -> send it (description + optional photo, multipart form)
 *   GET  /disputes/{id}           -> one dispute; the other side can reply here
 *   POST /disputes/{id}/reply     -> the other side's one reply
 *   GET  /disputes/{id}/photo     -> the photo, for the two sides
 */
@Controller
public class DisputeController {

    private final DisputeService disputeService;
    private final DocumentStorageService storage;

    public DisputeController(DisputeService disputeService, DocumentStorageService storage) {
        this.disputeService = disputeService;
        this.storage = storage;
    }

    @GetMapping("/disputes")
    public String mine(HttpSession session, Model model) {
        model.addAttribute("disputes", disputeService.listMine(me(session)));
        return "dispute/my-disputes";
    }

    @GetMapping("/disputes/new")
    public String newForm(@RequestParam(required = false) Long claimId, HttpSession session, Model model) {
        return formPage(model, session, claimId, null);
    }

    @PostMapping("/disputes")
    public String report(@RequestParam(required = false) Long claimId,
                         @RequestParam(required = false) String description,
                         @RequestParam(required = false) MultipartFile photo,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        try {
            Long id = disputeService.report(me(session), claimId, description, photo);
            redirect.addFlashAttribute("success", "Your dispute was sent. The other side can reply, and an "
                    + "administrator will decide. You'll get a notification.");
            return "redirect:/disputes/" + id;
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return formPage(model, session, claimId, description); // keep what was typed
        }
    }

    @GetMapping("/disputes/{id}")
    public String show(@PathVariable Long id, HttpSession session, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("d", disputeService.getForParty(me(session), id));
            return "dispute/dispute";
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
            return "redirect:/disputes";
        }
    }

    @PostMapping("/disputes/{id}/reply")
    public String reply(@PathVariable Long id, @RequestParam(required = false) String reply,
                        HttpSession session, RedirectAttributes redirect) {
        try {
            disputeService.reply(me(session), id, reply);
            redirect.addFlashAttribute("success", "Your reply was saved. The administrator will read both sides.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/disputes/" + id;
    }

    @GetMapping("/disputes/{id}/photo")
    public ResponseEntity<Resource> photo(@PathVariable Long id, HttpSession session) {
        try {
            return FileResponses.inline(storage, disputeService.photoForParty(me(session), id));
        } catch (BusinessRuleException e) {
            return ResponseEntity.notFound().build();
        }
    }

    private String formPage(Model model, HttpSession session, Long claimId, String description) {
        model.addAttribute("claims", disputeService.claimOptions(me(session)));
        model.addAttribute("chosenClaimId", claimId);
        model.addAttribute("typedDescription", description);
        return "dispute/new-dispute";
    }

    private static Long me(HttpSession session) {
        return ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
    }
}
