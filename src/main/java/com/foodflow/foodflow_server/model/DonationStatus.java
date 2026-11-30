package com.foodflow.foodflow_server.model;

/**
 * Status of a food donation (column food_donation.status).
 *
 * The SYSTEM sets the first status from the time left before expiry:
 * under 2 hours = NOT_ELIGIBLE, 2 to 4 hours = NEEDS_REVIEW, over 4 hours = AVAILABLE
 * (the 2h / 4h limits come from the eligibility_rule table, which an admin can change).
 *
 * All 7 values exist BEFORE the food_donation table is created on purpose: Hibernate adds a
 * CHECK rule listing the allowed values when it creates the table, and never updates it later.
 * The labels are only for pages: the table stores the NAME (e.g. "NEEDS_REVIEW"), so adding or
 * changing a label never touches the database.
 */
public enum DonationStatus {
    /** Eligible and visible to recipients; can be claimed. */
    AVAILABLE("Available"),
    /** 2 to 4 hours left: an administrator must check it first. */
    NEEDS_REVIEW("Needs review"),
    /** Under 2 hours left (or rejected by an admin): never shown to recipients. */
    NOT_ELIGIBLE("Not eligible"),
    /** A provider approved a claim on it. */
    CLAIMED("Claimed"),
    /** The claim was completed (picked up and inspected). */
    COMPLETED("Completed"),
    /** The provider cancelled the donation. */
    CANCELLED("Cancelled"),
    /** Nobody claimed it before its expiry time (set by the 5-minute expiry job). */
    EXPIRED("Expired");

    private final String label;

    DonationStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
