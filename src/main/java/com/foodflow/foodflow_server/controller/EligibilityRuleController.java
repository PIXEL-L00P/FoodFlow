package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.EligibilityRuleForm;
import com.foodflow.foodflow_server.dto.EligibilityRuleView;
import com.foodflow.foodflow_server.dto.SessionUser;
import com.foodflow.foodflow_server.service.BusinessRuleException;
import com.foodflow.foodflow_server.service.EligibilityRuleService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/**
 * "Manage Eligibility Rules".
 *
 *   GET  /admin/eligibility-rules   -> the current limits + the form (filled with them)
 *   POST /admin/eligibility-rules   -> save new limits
 *
 * Only administrators get here (AccessInterceptor).
 */
@Controller
public class EligibilityRuleController {

    private final EligibilityRuleService eligibilityRuleService;

    public EligibilityRuleController(EligibilityRuleService eligibilityRuleService) {
        this.eligibilityRuleService = eligibilityRuleService;
    }

    @GetMapping("/admin/eligibility-rules")
    public String show(Model model) {
        EligibilityRuleView current = eligibilityRuleService.view();
        EligibilityRuleForm form = new EligibilityRuleForm();
        form.setMinimumHours(current.minimumHours());   // the form starts with the current numbers
        form.setReviewHours(current.reviewHours());
        model.addAttribute("form", form);
        model.addAttribute("rules", current);
        return "admin/eligibility-rules";
    }

    @PostMapping("/admin/eligibility-rules")
    public String save(@Valid @ModelAttribute("form") EligibilityRuleForm form, BindingResult result,
                       HttpSession session, Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                Long adminId = ((SessionUser) session.getAttribute(SessionUser.SESSION_KEY)).userId();
                eligibilityRuleService.update(adminId, form.getMinimumHours(), form.getReviewHours());
                redirect.addFlashAttribute("success", "The eligibility rules were saved. They count for every "
                        + "donation posted or put back on the list from now on.");
                return "redirect:/admin/eligibility-rules";
            } catch (BusinessRuleException e) {
                model.addAttribute("error", e.getMessage());
            }
        }
        // Error: show the page again with what the admin typed (the form keeps it) and the message.
        model.addAttribute("rules", eligibilityRuleService.view());
        return "admin/eligibility-rules";
    }
}
