package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.EligibilityRuleView;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.EligibilityRule;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.EligibilityRuleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * The ONE place that knows the donation time limits (business rule "Donation eligibility"):
 *   less than the minimum hours left (2h)   -> NOT_ELIGIBLE / hidden from recipients
 *   between minimum and review hours (2-4h) -> NEEDS_REVIEW
 *   more than the review hours (4h)         -> AVAILABLE
 *
 * Search, the claim re-check and "back on the list" all ask this service,
 * so changing a limit on the admin page changes it everywhere at once. 
 * The numbers come from the eligibility_rule table.
 */
@Service
public class EligibilityRuleService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    private final EligibilityRuleRepository ruleRepository;
    private final AdministratorRepository administratorRepository;

    public EligibilityRuleService(EligibilityRuleRepository ruleRepository,
                                  AdministratorRepository administratorRepository) {
        this.ruleRepository = ruleRepository;
        this.administratorRepository = administratorRepository;
    }

    /** Donations with fewer hours left than this are NOT_ELIGIBLE, hidden from recipients and can't be claimed. */
    @Transactional(readOnly = true)
    public long getMinimumHours() {
        return currentRule().getMinimumHours();
    }

    /** Donations with fewer hours left than this (but at least the minimum) need an admin's review. */
    @Transactional(readOnly = true)
    public long getReviewHours() {
        return currentRule().getReviewHours();
    }

    @Transactional(readOnly = true)
    public EligibilityRuleView view() {
        EligibilityRule rule = currentRule();
        return new EligibilityRuleView(rule.getMinimumHours(), rule.getReviewHours(),
                rule.getUpdatedBy() == null ? "Default settings" : rule.getUpdatedBy().getFullName(),
                rule.getUpdatedAt() == null ? null : rule.getUpdatedAt().format(DATE_TIME));
    }

    /**
     * An administrator changes the limits (AccessInterceptor checks the
     * check for /admin/eligibility-rules). New limits count for donations posted or relisted FROM NOW ON;
     * donations that already have a status keep it (the expiry job still ends them at their expiry time).
     */
    @Transactional
    public void update(Long adminId, int minimumHours, int reviewHours) {
        if (reviewHours <= minimumHours) {
            throw new BusinessRuleException("The review limit must be MORE hours than the minimum "
                    + "(for example minimum 2, review 4)");
        }
        Administrator admin = administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));
        EligibilityRule rule = ruleRepository.findById(EligibilityRule.SINGLE_ROW_ID)
                .orElseGet(() -> ruleRepository.save(EligibilityRule.defaults()));
        rule.change(minimumHours, reviewHours, admin, LocalDateTime.now());
        // No save(): Hibernate writes the changed row when the transaction ends.
    }

    /**
     * The one row. If the table is still empty (first start), the defaults (2 h / 4 h) are returned and NOT
     * saved here, because reading must never write; the row is saved the first time an admin presses Save.
     */
    private EligibilityRule currentRule() {
        return ruleRepository.findById(EligibilityRule.SINGLE_ROW_ID).orElseGet(EligibilityRule::defaults);
    }
}
