package com.foodflow.foodflow_server.dto;

/**
 * One line of the recipient's "My claims" page (display-ready text only, like DonationCard).
 * The page never sees the DonationClaim entity, so it can never reach the provider's phone number.
 */
public record ClaimRow(Long id,
                       String foodName,
                       String providerName,
                       String pickupTime,      // the time the recipient chose, e.g. "19 Nov, 7:30 PM"
                       String statusLabel,     // friendly status, e.g. "Waiting for the provider"
                       String badgeClass,      // CSS class that picks the badge colour
                       String statusReason,    // rejection / cancel reason; null when there is none
                       boolean canCancel) {    // true only while the claim is PENDING
}
