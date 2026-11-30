package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The owner's "Add an administrator" form (/admin/admins).
 * The owner types a TEMPORARY password and gives it to the new admin (e.g. in person);
 * the new admin must replace it at the first login (mustChangePassword).
 */
public class NewAdminForm {

    @NotBlank(message = "Please enter the administrator's full name")
    @Size(max = 100, message = "Full name must be at most 100 characters")
    private String fullName;

    @NotBlank(message = "Please enter an email address")
    @Email(message = "Please enter a valid email address")
    @Size(max = 150, message = "Email must be at most 150 characters")
    private String email;

    @NotBlank(message = "Please enter a phone number")
    @Pattern(regexp = "^$|^[0-9+\\- ]{6,30}$", message = "Use digits, spaces, + or - only (6 to 30 characters)")
    private String phone;

    @NotNull(message = "Please choose a temporary password")
    @Size(min = 8, max = 72, message = "The temporary password must be 8 to 72 characters")
    private String temporaryPassword;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getTemporaryPassword() { return temporaryPassword; }
    public void setTemporaryPassword(String temporaryPassword) { this.temporaryPassword = temporaryPassword; }

}
