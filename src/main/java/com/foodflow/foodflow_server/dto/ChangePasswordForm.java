package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** The change-password form (/change-password). */
public class ChangePasswordForm {

    // Proves it's really the account owner (or, for a new admin, the temporary password).
    @NotBlank(message = "Please enter your current password")
    private String currentPassword;

    @NotNull(message = "Please choose a new password")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    private String newPassword;

    @NotBlank(message = "Please type the new password again")
    private String confirmPassword;

    public String getCurrentPassword() { return currentPassword; }
    public void setCurrentPassword(String currentPassword) { this.currentPassword = currentPassword; }

    public String getNewPassword() { return newPassword; }
    public void setNewPassword(String newPassword) { this.newPassword = newPassword; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    public boolean passwordsMatch() {
        return newPassword != null && newPassword.equals(confirmPassword);
    }
}
