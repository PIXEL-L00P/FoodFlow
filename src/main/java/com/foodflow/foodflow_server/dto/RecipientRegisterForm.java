package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.OrganizationType;
import com.foodflow.foodflow_server.model.Role;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * The recipient registration form (/register/recipient?type=...).
 * The organization type is chosen on the page before; the form carries it in a hidden field.
 */
public class RecipientRegisterForm extends VerifiableAccountForm {

    @NotBlank(message = "Please enter a name")
    @Size(max = 150, message = "Name must be at most 150 characters")
    private String organizationName;

    @NotNull(message = "Please choose an organization type")
    private OrganizationType organizationType;

    // Required or optional depending on the type (see AccountVerificationService).
    @Size(max = 50, message = "Registration number must be at most 50 characters")
    private String registrationNumber;

    public String getOrganizationName() { return organizationName; }
    public void setOrganizationName(String organizationName) { this.organizationName = organizationName; }

    public OrganizationType getOrganizationType() { return organizationType; }
    public void setOrganizationType(OrganizationType organizationType) { this.organizationType = organizationType; }

    public String getRegistrationNumber() { return registrationNumber; }
    public void setRegistrationNumber(String registrationNumber) { this.registrationNumber = registrationNumber; }

    /** Converts the form into the RegisterRequest that AuthService.register(...) accepts. */
    public RegisterRequest toRegisterRequest() {
        return new RegisterRequest(Role.RECIPIENT_ORGANIZATION, getFullName(), getEmail(), getPassword(),
                getPhone(), getAddress(), null, null, null,
                organizationName, organizationType, registrationNumber);
    }

    /** The verification details typed on this form (recipients have no event fields). */
    public VerificationDetails toVerificationDetails() {
        return new VerificationDetails(getNidNumber(), getReferenceName(), getReferencePhone(),
                getDescription(), null, null, null);
    }
}
