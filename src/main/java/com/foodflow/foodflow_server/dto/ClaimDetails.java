package com.foodflow.foodflow_server.dto;

/**
 * Everything the claim page (/claims/{id}) shows, for the person looking at it (display-ready text only).
 *
 * contactPerson and contactPhone are NULL until the claim is approved: ClaimService fills them only
 * when the status allows it, so the page cannot show a phone number too early even by mistake.
 */
public record ClaimDetails(Long id,
                           String foodName,
                           String quantity,
                           String statusLabel,
                           String badgeClass,
                           String statusReason,      // rejection / cancel reason; null when none
                           String pickupTime,        // the time chosen in the claim
                           String pickupWindow,      // the provider's window
                           String pickupLocation,    // exact place to collect
                           boolean viewerIsProvider, // decides which "back" link the page shows
                           String otherLabel,        // "Provider" or "Organization": who the other side is
                           String otherName,         // their business / organization name
                           String contactPerson,     // null before approval
                           String contactPhone,      // null before approval
                           boolean canConfirmPickup, // this side has not confirmed yet and the 24 hours are not over: shows the button
                           String collectedAt,       // when the FIRST confirmation happened; null until then
                           String confirmationText,  // "Confirmed by both" / "...recipient only" / "...provider only"; null if none
                           String confirmOpensAt,    // "Confirm pickup opens at ..." while the pickup time has not come yet; else null
                           boolean canInspect,       // true for the RECIPIENT while COLLECTED and before the 24-hour deadline
                           String inspectDeadline,   // "inspect before ..." for the RECIPIENT while COLLECTED; null otherwise
                           boolean canDistribute,    // true for the RECIPIENT when COMPLETED and no distribution reported yet
                           boolean canCancelByProvider) { // true for the PROVIDER while APPROVED: shows "Cancel the donation"
}
