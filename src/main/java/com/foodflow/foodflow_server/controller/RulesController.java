package com.foodflow.foodflow_server.controller;

import com.foodflow.foodflow_server.dto.RulesNumbers;
import com.foodflow.foodflow_server.service.EligibilityRuleService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * The Platform rules pages. PUBLIC (AccessInterceptor), because the register
 * forms link to them: people must be able to read the rules BEFORE they agree to them.
 *
 *   GET /rules            -> choose: rules for food providers / for recipients (admins use this one)
 *   GET /rules/provider   -> the provider's rules
 *   GET /rules/recipient  -> the recipient's rules
 *
 * Every number comes from RulesNumbers (EligibilityRuleService + PlatformRules), never typed in a page.
 */
@Controller
public class RulesController {

    private final EligibilityRuleService eligibilityRuleService;

    public RulesController(EligibilityRuleService eligibilityRuleService) {
        this.eligibilityRuleService = eligibilityRuleService;
    }

    @GetMapping("/rules")
    public String index() {
        return "rules/index";
    }

    @GetMapping("/rules/provider")
    public String provider(Model model) {
        model.addAttribute("r", numbers());
        return "rules/provider";
    }

    @GetMapping("/rules/recipient")
    public String recipient(Model model) {
        model.addAttribute("r", numbers());
        return "rules/recipient";
    }

    private RulesNumbers numbers() {
        return RulesNumbers.of(eligibilityRuleService.getMinimumHours(), eligibilityRuleService.getReviewHours());
    }
}
