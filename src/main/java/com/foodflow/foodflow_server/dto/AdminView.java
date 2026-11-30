package com.foodflow.foodflow_server.dto;

/**
 * One row of the supreme admin's "Administrators" list (never the password hash).
 *
 * @param owner              true for the supreme admin (who can't be deactivated)
 * @param active             true when the admin can log in
 * @param mustChangePassword true while the admin still has the temporary password
 * @param lastLogin          exact date of the last login, or "Never"
 * @param activity           the activity label ("Active this week", ...)
 */
public record AdminView(Long adminId, String fullName, String email, String phone,
                        String roleLabel, boolean owner, boolean active, String statusReason,
                        boolean mustChangePassword, String createdBy, String createdAt,
                        String lastLogin, ActivityLabel activity) {
}
