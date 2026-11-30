package com.foodflow.foodflow_server.dto;

/**
 * One claim on the provider's "Claims to review" page (display-ready text only).
 * It has NO phone number: phone numbers are shown only after a claim is approved.
 */
public record ProviderClaimRow(Long id,
                               String foodName,
                               String quantity,        // e.g. "40 portions"
                               String recipientName,   // the organization's name
                               String activityLabel,   // e.g. "Active this week" (ActivityLabel)
                               String activityBadge,   // CSS class for that label
                               String pickupTime,      // the time the recipient chose
                               String pickupWindow) {  // the provider's own window, to compare with
}
