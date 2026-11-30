package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * The editable donation time limits,
 * table "eligibility_rule". The SYSTEM decides a new donation's status from the hours left before expiry:
 *
 *     hours left <  minimumHours                 -> NOT_ELIGIBLE (too close to expiry)
 *     minimumHours <= hours left < reviewHours   -> NEEDS_REVIEW (an admin checks it first)
 *     hours left >= reviewHours                  -> AVAILABLE
 *
 * ONE ROW ONLY (id = 1): there is exactly one set of limits for the whole website. Keeping them in the
 * database (not in the code) is what lets an administrator change them on a page without a programmer.
 * The row is created automatically with 2 h / 4 h the first time the limits are needed
 * (EligibilityRuleService), so nobody has to type it in by hand.
 */
@Entity
@Table(name = "eligibility_rule")
public class EligibilityRule {

    /** Always 1: not generated, because there is only ever this one row. */
    public static final long SINGLE_ROW_ID = 1L;
    public static final int DEFAULT_MINIMUM_HOURS = 2;
    public static final int DEFAULT_REVIEW_HOURS = 4;

    @Id
    @Column(name = "rule_id")
    private Long ruleId;

    @Column(nullable = false)
    private int minimumHours;

    @Column(nullable = false)
    private int reviewHours;

    /** Who changed the limits last and when (empty while they are still the defaults). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by_admin_id")
    private Administrator updatedBy;

    private LocalDateTime updatedAt;

    /** For JPA only. */
    protected EligibilityRule() {
    }

    /** The first row, with the agreed defaults (2 h / 4 h). */
    public static EligibilityRule defaults() {
        EligibilityRule rule = new EligibilityRule();
        rule.ruleId = SINGLE_ROW_ID;
        rule.minimumHours = DEFAULT_MINIMUM_HOURS;
        rule.reviewHours = DEFAULT_REVIEW_HOURS;
        return rule;
    }

    /** New limits (EligibilityRuleService checks them first). */
    public void change(int minimumHours, int reviewHours, Administrator by, LocalDateTime now) {
        this.minimumHours = minimumHours;
        this.reviewHours = reviewHours;
        this.updatedBy = by;
        this.updatedAt = now;
    }

    public Long getRuleId() { return ruleId; }
    public int getMinimumHours() { return minimumHours; }
    public int getReviewHours() { return reviewHours; }
    public Administrator getUpdatedBy() { return updatedBy; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
}
