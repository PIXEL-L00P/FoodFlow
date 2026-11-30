package com.foodflow.foodflow_server.dto;

import java.util.List;

/**
 * The small read-only objects the dispute pages use (DTOs, never the entities), kept together in one file
 * because they only make sense together. Each one is a Java record: a short class that only holds values.
 */
public final class DisputeViews {

    private DisputeViews() {
    }

    /** One line in the "Which claim?" dropdown, e.g. "Claim #12 · Biryani · Hope Shelter · 22 Nov · Completed". */
    public record ClaimOption(Long claimId, String label) {
    }

    /**
     * A dispute as its two sides see it (and the top part of the admin's page).
     * @param canReply true for the OTHER side while it is open and they haven't replied yet
     */
    public record DisputeView(Long disputeId, Long claimId, String claimLabel, String status, String statusLabel,
                              Long reportedById, String reportedByName, String reportedByRole,
                              Long otherId, String otherName, String otherRole,
                              String description, boolean hasPhoto, String createdAt,
                              String reply, String repliedAt,
                              String resolutionNotes, String resolvedByName, String resolvedAt,
                              boolean canReply) {
    }

    /** One fact on the claim timeline, e.g. ("22 Nov, 3:10 PM", "Claim submitted for pickup at 7:00 PM"). */
    public record TimelineEntry(String when, String what) {
    }

    /**
     * One side of the claim as the ADMIN sees it: contact details (to phone them), activity and marks.
     * @param role "Food provider" or "Recipient"
     */
    public record Party(Long userId, String name, String role, String contactName, String phone, String email,
                        ActivityLabel activity, int negativeMarks) {
    }

    /** Everything the administrator needs to decide one dispute. */
    public record DisputeCase(DisputeView dispute, List<TimelineEntry> timeline, Party reporter, Party other) {
    }
}
