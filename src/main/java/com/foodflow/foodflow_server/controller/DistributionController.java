package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.ClaimDetails;
import com.foodflow.foodflow_server.dto.DistributionForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ClaimService;
import com.foodflow.foodflow_server.service.DistributionService;
import jakarta.servlet.http.HttpSession;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The recipient's distribution pages:
 *   /recipient/distribution            the list (to do + done, with the proof status)
 *   /recipient/distribution/{claimId}  the form: how the food was given out + the proof photo
 * AccessInterceptor: "/recipient/**" is for recipient organizations only; DistributionService also
 * checks that the claim is THIS recipient's and COMPLETED.
 */
@Controller
public class DistributionController {

    private final DistributionService distributionService;
    private final ClaimService claimService;

    public DistributionController(DistributionService distributionService, ClaimService claimService) {
        this.distributionService = distributionService;
        this.claimService = claimService;
    }

    @GetMapping("/recipient/distribution")
    public String list(HttpSession session, Model model) {
        Long recipientId = currentUser(session).userId();
        model.addAttribute("ready", distributionService.listReady(recipientId));
        model.addAttribute("recorded", distributionService.listRecorded(recipientId));
        return "distribution/distribution-list";
    }

    @GetMapping("/recipient/distribution/{claimId}")
    public String form(@PathVariable Long claimId, HttpSession session, Model model) {
        model.addAttribute("form", new DistributionForm());
        return showForm(claimId, session, model);
    }

    /**
     * The form is multipart (it carries a file), so the photo arrives as a MultipartFile named "proof".
     * A browser never refills a file input after an error, so the user chooses the photo again.
     */
    @PostMapping("/recipient/distribution/{claimId}")
    public String submit(@PathVariable Long claimId, @ModelAttribute("form") DistributionForm form,
                         BindingResult result, @RequestParam(name = "proof", required = false) MultipartFile proof,
                         HttpSession session, Model model, RedirectAttributes redirect) {
        Long recipientId = currentUser(session).userId();
        // Rule problems next to the inputs; a text that is not a number/date is already in "result".
        Map<String, String> problems = distributionService.findProblems(recipientId, claimId, form, proof);
        problems.forEach((field, message) -> {
            if ("proof".equals(field)) {
                model.addAttribute("proofError", message);
            } else if (!result.hasFieldErrors(field)) {
                result.rejectValue(field, "invalid", message);
            }
        });
        if (result.hasErrors() || model.containsAttribute("proofError")) {
            return showForm(claimId, session, model);
        }
        try {
            distributionService.record(recipientId, claimId, form, proof);
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return showForm(claimId, session, model);
        }
        redirect.addFlashAttribute("success",
                "The distribution was saved. An administrator will check your photo.");
        return "redirect:/recipient/distribution";
    }

    private String showForm(Long claimId, HttpSession session, Model model) {
        ClaimDetails claim;
        try {
            claim = claimService.getDetails(currentUser(session).userId(), claimId); // also checks who you are
        } catch (BusinessRuleException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("claim", claim);
        return "distribution/distribution-form";
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
