package com.foodflow.foodflow_server.dto;

/** One finished distribution on the recipient's "Distribution" page (display-ready text only). */
public record DistributionRow(Long claimId,
                              String foodName,
                              String distributionTime,
                              int peopleServed,
                              String quantity,       // e.g. "35 portions"
                              String proofLabel,     // "Waiting for the administrator" / "Verified" / "Rejected"
                              String proofBadge,     // CSS class for that label
                              String proofReason) {  // the administrator's reason when rejected; null otherwise
}
