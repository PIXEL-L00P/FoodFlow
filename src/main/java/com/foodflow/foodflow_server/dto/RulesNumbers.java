package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.service.PlatformRules;

/**
 * Every number the Platform rules pages show, taken from the SAME places the code uses:
 * the donation time limits from EligibilityRuleService (editable by an admin) and everything else from
 * PlatformRules. So a page can never show an old number. (Pages can't read Java constants directly in
 * Thymeleaf 3.1, so they get this small object instead.)
 */
public record RulesNumbers(long minimumHours, long reviewHours, int windowDays,
                           int freeCancelledApproved, int freeMissedInspections, int freeFailedProofs,
                           int freeUnanswered, int freeCancelledAfterApproval,
                           int freeMissedConfirmations,
                           int providerAnswerHours, int confirmationHours, int inspectionHours) {

    public static RulesNumbers of(long minimumHours, long reviewHours) {
        return new RulesNumbers(minimumHours, reviewHours, PlatformRules.WINDOW_DAYS,
                PlatformRules.FREE_CANCELLED_APPROVED_CLAIMS, PlatformRules.FREE_MISSED_INSPECTIONS,
                PlatformRules.FREE_FAILED_PROOFS, PlatformRules.FREE_UNANSWERED_CLAIMS,
                PlatformRules.FREE_CANCELLED_AFTER_APPROVAL, PlatformRules.FREE_MISSED_CONFIRMATIONS,
                PlatformRules.PROVIDER_ANSWER_HOURS,
                PlatformRules.CONFIRMATION_HOURS, PlatformRules.INSPECTION_HOURS);
    }

    /**
     * "5th" for a free limit of 4: the first time that costs a mark, as an English ordinal
     * (1st, 2nd, 3rd, 4th ... 11th, 12th, 13th, 21st ...), so the pages never do the +1 or the ending themselves.
     */
    public String fromThe(int free) {
        int n = free + 1;
        int lastTwo = n % 100;
        String ending = (lastTwo >= 11 && lastTwo <= 13) ? "th" : switch (n % 10) {
            case 1 -> "st";
            case 2 -> "nd";
            case 3 -> "rd";
            default -> "th";
        };
        return n + ending;
    }
}
