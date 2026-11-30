package com.foodflow.foodflow_server.model;

/**
 * Status of a recipient's claim on a donation (column donation_claim.status).
 * Normal path: PENDING -> APPROVED -> COLLECTED (pickup confirmed) -> COMPLETED (inspection).
 * Changing these COMMENTS never touches the database; adding a VALUE would.
 *
 * All 7 values exist BEFORE the donation_claim table is created on purpose: Hibernate adds a
 * CHECK rule listing the allowed values when it creates the table, and never updates it later.
 */
public enum ClaimStatus {
    /** Submitted by the recipient, waiting for the provider's decision. */
    PENDING,
    /** The provider accepted it; the donation becomes CLAIMED. */
    APPROVED,
    /** The provider refused it; the reason is kept in statusReason. */
    REJECTED,
    /**
     * The recipient withdrew it (PENDING free, APPROVED counted), the provider cancelled after approving,
     * or the system closed it because the provider did not answer within 1 hour / before the pickup time.
     */
    CANCELLED,
    /** The first side (recipient OR provider) confirmed the pickup, within 24 hours after the pickup time. */
    COLLECTED,
    /** Food inspection recorded (or its 24-hour deadline passed); the system then issues the provider's certificate. */
    COMPLETED,
    /**
     * NEITHER side confirmed the pickup within 24 hours after the pickup time (page label "Pickup not confirmed").
     * The donation is not relisted; marks follow PlatformRules (PICKUP_NOT_CONFIRMED, both sides).
     */
    MISSED
}
