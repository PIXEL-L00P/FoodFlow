package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ProofStorageService;
import com.foodflow.foodflow_server.service.ProofVerificationService;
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
 * The administrators' "Distribution proofs" page:
 *   GET  /admin/proofs             proofs waiting for a decision, with the photo
 *   POST /admin/proofs/{id}/verify accept the proof
 *   POST /admin/proofs/{id}/reject refuse it (a reason is required)
 *   GET  /admin/proofs/{id}/photo  the photo itself (shown inside the page by an image tag)
 * Every URL starts with /admin/, so AccessInterceptor lets ONLY administrators in (owner and admins).
 */
@Controller
public class AdminProofController {

    private final ProofVerificationService verificationService;
    private final ProofStorageService proofStorage;

    public AdminProofController(ProofVerificationService verificationService, ProofStorageService proofStorage) {
        this.verificationService = verificationService;
        this.proofStorage = proofStorage;
    }

    @GetMapping("/admin/proofs")
    public String list(Model model) {
        model.addAttribute("proofs", verificationService.listPending());
        return "distribution/admin-proofs";
    }

    @PostMapping("/admin/proofs/{id}/verify")
    public String verify(@PathVariable Long id, HttpSession session, RedirectAttributes redirect) {
        try {
            verificationService.verify(currentUser(session).userId(), id);
            redirect.addFlashAttribute("success", "The proof was verified. The organization's reputation went up.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/proofs";
    }

    /** The reason comes from the text box next to the buttons; the service refuses an empty one. */
    @PostMapping("/admin/proofs/{id}/reject")
    public String reject(@PathVariable Long id, @RequestParam(required = false) String reason,
                         HttpSession session, RedirectAttributes redirect) {
        try {
            verificationService.reject(currentUser(session).userId(), id, reason);
            redirect.addFlashAttribute("success", "The proof was rejected. The organization got a negative mark.");
        } catch (BusinessRuleException e) {
            redirect.addFlashAttribute("error", e.getMessage());
        }
        return "redirect:/admin/proofs";
    }

    /**
     * Sends the photo to the browser: Content-Type tells it it's an image, "inline" shows it in the page
     * instead of downloading it. The path comes from the database and ProofStorageService.resolve refuses
     * anything outside the uploads folder.
     */
    @GetMapping("/admin/proofs/{id}/photo")
    public ResponseEntity<Resource> photo(@PathVariable Long id) {
        StoredDocument photo;
        try {
            photo = verificationService.findPhoto(id);
        } catch (BusinessRuleException e) {
            return ResponseEntity.notFound().build();
        }
        Path file = proofStorage.resolve(photo.path());
        if (!Files.exists(file)) {
            return ResponseEntity.notFound().build();
        }
        MediaType type = MediaTypeFactory.getMediaType(file.getFileName().toString())
                .orElse(MediaType.APPLICATION_OCTET_STREAM);
        String name = photo.originalName() == null ? file.getFileName().toString() : photo.originalName();
        return ResponseEntity.ok()
                .contentType(type)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.inline().filename(name, StandardCharsets.UTF_8).build().toString())
                .body(new FileSystemResource(file));
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
