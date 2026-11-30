package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.ClaimDetails;
import com.foodflow.foodflow_server.dto.InspectionForm;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.model.FoodCondition;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.ClaimService;
import com.foodflow.foodflow_server.service.InspectionService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * The food inspection form: /recipient/claims/{id}/inspection.
 * AccessInterceptor: "/recipient/**" is for recipient organizations only; InspectionService also
 * checks that the claim is THIS recipient's and that it is COLLECTED.
 */
@Controller
public class InspectionController {

    private final InspectionService inspectionService;
    private final ClaimService claimService;

    public InspectionController(InspectionService inspectionService, ClaimService claimService) {
        this.inspectionService = inspectionService;
        this.claimService = claimService;
    }

    @GetMapping("/recipient/claims/{id}/inspection")
    public String form(@PathVariable Long id, HttpSession session, Model model) {
        model.addAttribute("form", new InspectionForm());
        return showForm(id, session, model);
    }

    @PostMapping("/recipient/claims/{id}/inspection")
    public String submit(@PathVariable Long id, @Valid @ModelAttribute("form") InspectionForm form,
                         BindingResult result, HttpSession session, Model model, RedirectAttributes redirect) {
        if (result.hasErrors()) {
            return showForm(id, session, model);
        }
        try {
            inspectionService.recordInspection(currentUser(session).userId(), id, form);
        } catch (BusinessRuleException e) {
            model.addAttribute("error", e.getMessage());
            return showForm(id, session, model);
        }
        redirect.addFlashAttribute("success", "The inspection was saved. The claim is completed. Thank you!");
        return "redirect:/claims/" + id;
    }

    /** Fills the page data. The claim summary comes from ClaimService.getDetails (it also checks who you are). */
    private String showForm(Long id, HttpSession session, Model model) {
        ClaimDetails claim;
        try {
            claim = claimService.getDetails(currentUser(session).userId(), id);
        } catch (BusinessRuleException e) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND);
        }
        model.addAttribute("claim", claim);
        model.addAttribute("conditions", FoodCondition.values()); // dropdown options
        return "inspection/inspection-form";
    }

    private static SessionUser currentUser(HttpSession session) {
        return (SessionUser) session.getAttribute(SessionUser.SESSION_KEY);
    }
}
