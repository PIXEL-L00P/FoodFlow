package com.foodflow.foodflow_server.model;

import com.foodflow.foodflow_server.service.PlatformRules;

/**
 * Every event that COUNTS towards a negative mark, plus the two admin adjustments
 * (business rule "Negative marks"). Stored by NAME in mark_event.type.
 * Add new values BEFORE the table exists.
 *
 * Each value knows who it applies to and how many are free in the last 30 days (from PlatformRules),
 * so the counting rule is written once for all of them.
 */
public enum MarkEventType {

    CANCELLED_APPROVED_CLAIM("Cancelled approved claims", Side.RECIPIENT, PlatformRules.FREE_CANCELLED_APPROVED_CLAIMS),
    MISSED_INSPECTION("Missed food inspections", Side.RECIPIENT, PlatformRules.FREE_MISSED_INSPECTIONS),
    FAILED_PROOF("Rejected distribution proofs", Side.RECIPIENT, PlatformRules.FREE_FAILED_PROOFS),
    UNANSWERED_CLAIM("Claims not answered in time", Side.PROVIDER, PlatformRules.FREE_UNANSWERED_CLAIMS),
    CANCELLED_AFTER_APPROVAL("Cancelled after approving a claim", Side.PROVIDER, PlatformRules.FREE_CANCELLED_AFTER_APPROVAL),
    MISSED_CONFIRMATION("Missed pickup confirmations", Side.BOTH, PlatformRules.FREE_MISSED_CONFIRMATIONS),
    /** Neither side confirmed. Recorded under its own name for the history, but counted together with
     *  MISSED_CONFIRMATION (see countedAs). */
    PICKUP_NOT_CONFIRMED("Pickups nobody confirmed", Side.BOTH, PlatformRules.FREE_MISSED_CONFIRMATIONS),
    /** An administrator added a mark (e.g. a no-show decided in a dispute). Always -1, never "free". */
    ADMIN_ADDED("Added by an administrator", Side.BOTH, 0),
    /** An administrator took a mark back. */
    ADMIN_REMOVED("Removed by an administrator", Side.BOTH, 0);

    /** Who an event type can happen to. */
    public enum Side { PROVIDER, RECIPIENT, BOTH }

    private final String label;
    private final Side side;
    private final int free;

    MarkEventType(String label, Side side, int free) {
        this.label = label;
        this.side = side;
        this.free = free;
    }

    public String getLabel() { return label; }
    public Side getSide() { return side; }
    /** How many are free in the last 30 days; the next one costs a mark. */
    public int getFree() { return free; }

    /** True for the counted events (not the admin adjustments). */
    public boolean isCounted() {
        return this != ADMIN_ADDED && this != ADMIN_REMOVED;
    }

    /**
     * The counter this event belongs to. Almost every type has its own; the two ways of missing a pickup
     * confirmation share ONE counter and one free allowance: whether or not the other side
     * confirmed, YOU did not.
     */
    public MarkEventType countedAs() {
        return this == PICKUP_NOT_CONFIRMED ? MISSED_CONFIRMATION : this;
    }

    public boolean appliesToProvider() { return side != Side.RECIPIENT; }
    public boolean appliesToRecipient() { return side != Side.PROVIDER; }
}
