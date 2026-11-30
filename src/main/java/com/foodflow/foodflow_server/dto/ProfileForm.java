package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The "My profile" form (/profile): the details a user may change themselves.
 *
 * NOT here on purpose:
 *   - email: it is the login name; changing it would need a new check
 *   - license / registration number, account type, NID: changing them would skip the verification,
 *     so they can only be corrected by an administrator
 *   - password: has its own page (/change-password)
 */
public class ProfileForm {

    @NotBlank(message = "Please enter your full name")
    @Size(max = 100, message = "Full name must be at most 100 characters")
    private String fullName;

    @NotBlank(message = "Please enter a phone number")
    @Pattern(regexp = "^$|^[0-9+\\- ]{6,30}$", message = "Use digits, spaces, + or - only (6 to 30 characters)")
    private String phone;

    // Required for providers and recipients (checked in ProfileService); optional for administrators.
    @Size(max = 255, message = "Address must be at most 255 characters")
    private String address;

    // The business / organization / volunteer name. Required for providers and recipients.
    @Size(max = 150, message = "Name must be at most 150 characters")
    private String organizationName;

    // Providers and recipients only: which details to show on the public profile (three separate tick boxes).
    private boolean showNameOnProfile;
    private boolean showPhoneOnProfile;
    private boolean showEmailOnProfile;

    public boolean isShowNameOnProfile() { return showNameOnProfile; }
    public void setShowNameOnProfile(boolean show) { this.showNameOnProfile = show; }
    public boolean isShowPhoneOnProfile() { return showPhoneOnProfile; }
    public void setShowPhoneOnProfile(boolean show) { this.showPhoneOnProfile = show; }
    public boolean isShowEmailOnProfile() { return showEmailOnProfile; }
    public void setShowEmailOnProfile(boolean show) { this.showEmailOnProfile = show; }

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }
}
