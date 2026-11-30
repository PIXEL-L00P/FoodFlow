package com.foodflow.foodflow_server.dto;

/**
 * One row of the admin's "User accounts" page (providers and recipients only; never the password hash).
 *
 * @param status     the enum name (ACTIVE, PENDING_REVIEW, REJECTED, SUSPENDED), used to pick the buttons
 * @param lastLogin  the exact date for administrators, or "Never"
 * @param activity   the same label other users see ("Active this week", ...)
 * @param negativeMarks the account's total negative marks (details on /admin/users/{id}/marks)
 */
public record UserAccountView(Long userId, String name, String contactName, String email, String phone,
                              String roleLabel, String typeLabel, String status, String statusLabel,
                              String statusReason, String lastLogin, ActivityLabel activity, String registeredAt,
                              int negativeMarks) {
}
