package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.ProviderType;
import com.foodflow.foodflow_server.model.Role;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * The food provider registration form (/register/provider?type=...).
 * The provider type is chosen on the page before; the form carries it in a hidden field.
 */
public class ProviderRegisterForm extends VerifiableAccountForm {

    @NotBlank(message = "Please enter a name")
    @Size(max = 150, message = "Name must be at most 150 characters")
    private String businessName;

    @NotNull(message = "Please choose a provider type")
    private ProviderType providerType;

    // Required or optional depending on the type (see AccountVerificationService).
    @Size(max = 50, message = "License number must be at most 50 characters")
    private String licenseNumber;

    // Event organizers without a license:
    @Size(max = 150, message = "Event name must be at most 150 characters")
    private String eventName;

    // <input type="date"> sends "2026-11-25"; ISO.DATE tells Spring to read that format.
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    @FutureOrPresent(message = "The event date can't be in the past")
    private LocalDate eventDate;

    @Size(max = 255, message = "Venue must be at most 255 characters")
    private String eventVenue;

    public String getBusinessName() { return businessName; }
    public void setBusinessName(String businessName) { this.businessName = businessName; }

    public ProviderType getProviderType() { return providerType; }
    public void setProviderType(ProviderType providerType) { this.providerType = providerType; }

    public String getLicenseNumber() { return licenseNumber; }
    public void setLicenseNumber(String licenseNumber) { this.licenseNumber = licenseNumber; }

    public String getEventName() { return eventName; }
    public void setEventName(String eventName) { this.eventName = eventName; }

    public LocalDate getEventDate() { return eventDate; }
    public void setEventDate(LocalDate eventDate) { this.eventDate = eventDate; }

    public String getEventVenue() { return eventVenue; }
    public void setEventVenue(String eventVenue) { this.eventVenue = eventVenue; }

    /** Converts the form into the RegisterRequest that AuthService.register(...) accepts. */
    public RegisterRequest toRegisterRequest() {
        return new RegisterRequest(Role.FOOD_PROVIDER, getFullName(), getEmail(), getPassword(),
                getPhone(), getAddress(), businessName, providerType, licenseNumber,
                null, null, null);
    }

    /** The verification details typed on this form. */
    public VerificationDetails toVerificationDetails() {
        return new VerificationDetails(getNidNumber(), getReferenceName(), getReferencePhone(),
                getDescription(), eventName, eventDate, eventVenue);
    }
}
