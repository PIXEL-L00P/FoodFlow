package com.foodflow.foodflow_server.dto;

/**
 * The current limits as shown on "Manage Eligibility Rules".
 *
 * @param updatedBy "Default settings" if nobody changed them yet, otherwise the admin's name
 * @param updatedAt readable date, or null if never changed
 */
public record EligibilityRuleView(int minimumHours, int reviewHours, String updatedBy, String updatedAt) {
}
