package com.foodflow.foodflow_server.model;

/**
 * The ONE status every user account has.
 *
 * Why an enum and not a String: a String could hold any typo ("Actve", "pending"),
 * and the compiler would never notice. An enum allows ONLY these values,
 * so a mistake is caught when the code is compiled, not when a user is stuck.
 *
 * Only ACTIVE accounts can log in. The reason for every other status is kept in User.statusReason.
 * The label is the text shown on pages; the database stores the name (e.g. PENDING_REVIEW).
 */
public enum AccountStatus {
    /** Passed the automatic checks (or an admin approved it): the user can work normally. */
    ACTIVE("Active"),
    /** Automatic checks failed or were unclear: waiting for an administrator to decide. */
    PENDING_REVIEW("Pending review"),
    /** An administrator rejected the account at review. */
    REJECTED("Rejected"),
    /**
     * Blocked later by an administrator, e.g. after repeated missed pickups,
     * or a deactivated administrator (only the owner can do that). Can be made ACTIVE again.
     */
    SUSPENDED("Suspended");

    private final String label;

    AccountStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
