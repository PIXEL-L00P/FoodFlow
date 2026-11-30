package com.foodflow.foodflow_server.dto;

/**
 * One proof waiting for an administrator, on the "Distribution proofs" page (display-ready text only).
 * The photo itself is not here: the page shows it with an image tag pointing to /admin/proofs/{id}/photo.
 */
public record ProofReviewRow(Long proofId,
                             String foodName,
                             String quantityDonated,    // what the provider donated, e.g. "40 portions"
                             String recipientName,      // the organization that reports the distribution
                             int reputationScore,       // their current score, for the administrator's context
                             int negativeMarkCount,
                             String distributionTime,   // when they say it was given out
                             int peopleServed,
                             String quantityDistributed,// what they say they gave out, e.g. "35 portions"
                             String notes,              // null when empty
                             String uploadedAt) {
}
