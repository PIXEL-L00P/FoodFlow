package com.foodflow.foodflow_server.dto;

/**
 * The read-only part of "My profile": what the user can see but not change themselves.
 *
 * @param organizationLabel the label for the editable name field ("Business name", "Organization name", ...),
 *                          or null for administrators (they have no organization name)
 * @param numberLabel       "Trade license number" / "Registration number", or null when not used
 */
public record ProfileInfo(String email, String roleLabel, String typeLabel, String statusLabel,
                          String registeredAt, String lastLogin, ActivityLabel activity,
                          String organizationLabel, String numberLabel, String number) {
}
