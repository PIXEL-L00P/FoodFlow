package com.foodflow.foodflow_server.dto;

/**
 * One NEEDS_REVIEW donation on the admin's "Flagged donations" page (a DTO, never the entity).
 *
 * @param timeLeft  readable, e.g. "2 h 35 min left" or "Expired"
 * @param tooLate   true when less than the minimum time is left now: approving makes no sense any more
 *                  (recipients couldn't collect it in time), so the page suggests rejecting it
 * @param activity  the provider's activity label ("Active today", ...)
 */
public record FlaggedDonationView(Long donationId, String foodName, String foodType, String quantity,
                                  String area, String pickupLocation, String pickupWindow, String expiry,
                                  String timeLeft, boolean tooLate, String packaging, String handling,
                                  String providerName, String providerType, ActivityLabel activity,
                                  String postedAt, String statusReason) {
}
