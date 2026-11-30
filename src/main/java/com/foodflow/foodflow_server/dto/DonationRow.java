package com.foodflow.foodflow_server.dto;

/**
 * One donation in the provider's "My donations" history (a DTO: the page never gets the entity).
 *
 * @param status       the status NAME (e.g. "NEEDS_REVIEW"), for choosing the badge colour on the page
 * @param statusLabel  readable, e.g. "Needs review"
 * @param statusReason why the system / an admin set the status (may be empty)
 * @param canEdit      AVAILABLE or NEEDS_REVIEW and no claim on it yet
 * @param canCancel    same condition (after a claim, cancelling goes through the claim)
 * @param claimNote    e.g. "A recipient's claim is waiting for your answer", or null
 */
public record DonationRow(Long donationId, String foodName, String foodType, String quantity, String area,
                          String pickupLocation, String pickupWindow, String expiry, String postedAt,
                          String status, String statusLabel, String statusReason,
                          boolean canEdit, boolean canCancel, String claimNote) {
}
