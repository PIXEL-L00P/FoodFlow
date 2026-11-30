package com.foodflow.foodflow_server.service;

/**
 * THE ONE PLACE for the negative-mark limits (business rule "Negative marks").
 * The mark rules (NegativeMarkService), the "My negative marks" counters on the profile and the
 * Platform rules pages all read these numbers, so they can never disagree. Change a number here and
 * every page changes with it. (The donation time limits are NOT here: an admin edits those on the
 * Eligibility rules page, see EligibilityRuleService.)
 *
 * How to read a "free" number: FREE_x = 4 means the first 4 times in the last 30 days are free,
 * and "from the 5th on" each one costs -1. FREE = 0 means every single one costs -1.
 */
public final class PlatformRules {

    private PlatformRules() {
        // only constants: nobody creates a PlatformRules object
    }

    /** Every count is over the rolling last 30 days (not a calendar month). */
    public static final int WINDOW_DAYS = 30;

    /** Every negative mark is a whole mark. */
    public static final int MARK = 1;

    // ---- recipient ----
    /** Cancelling an APPROVED claim (cancelling a PENDING claim is always free). */
    public static final int FREE_CANCELLED_APPROVED_CLAIMS = 4;
    public static final int FREE_MISSED_INSPECTIONS = 4;
    /** A rejected distribution proof: every one costs a mark. */
    public static final int FREE_FAILED_PROOFS = 0;

    // ---- provider ----
    /** A claim the provider didn't answer in time (auto-cancelled): from the 11th on. */
    public static final int FREE_UNANSWERED_CLAIMS = 10;
    /** Cancelling after approving a claim: every one costs a mark. */
    public static final int FREE_CANCELLED_AFTER_APPROVAL = 0;

    // ---- both sides ----
    /** You didn't confirm the pickup within 24 hours (whether or not the other side did): ONE shared count. */
    public static final int FREE_MISSED_CONFIRMATIONS = 4;

    // ---- times used by the claim rules, written down here so the rules pages can show them ----
    public static final int PROVIDER_ANSWER_HOURS = 1;
    public static final int CONFIRMATION_HOURS = 24;
    public static final int INSPECTION_HOURS = 24;
}
