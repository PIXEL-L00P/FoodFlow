package com.foodflow.foodflow_server.dto;

/** A completed claim whose distribution is not reported yet (a "to do" line on the Distribution page). */
public record ReadyClaimRow(Long claimId,
                            String foodName,
                            String quantity,       // e.g. "40 portions"
                            String providerName,
                            String receivedAt) {   // when the inspection completed the claim
}
