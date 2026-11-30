package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.OrganizationType;
import com.foodflow.foodflow_server.model.ProviderType;
import com.foodflow.foodflow_server.model.Role;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * Everything a registration needs (fullName, email,
 * password, phone, address, role), plus the extra fields each role needs.
 *
 * WHAT IS A DTO? A "Data Transfer Object": a small class that only carries data in or out
 * of the server. We never let the client send an ENTITY directly, because then a user could
 * set fields they must not touch (accountStatus = ACTIVE, reputationScore = 999, ...).
 * With a DTO, only the fields listed here are accepted.
 *
 * WHY A RECORD? "record" is a short Java class for data: Java writes the constructor,
 * getters (fullName(), email(), ...), equals and toString for us.
 *
 * The annotations (@NotBlank, @Email, ...) are checked by Bean Validation when the
 * register form is checked (@Valid). If one fails, the form is shown again with
 * the message below, before anything is saved.
 *
 * Role-specific fields (businessName, organizationType, ...) are checked in AuthService,
 * because which ones are required depends on the role.
 */
public record RegisterRequest(

        // FOOD_PROVIDER or RECIPIENT_ORGANIZATION (administrators can't sign up themselves).
        @NotNull(message = "role is required")
        Role role,

        @NotBlank(message = "fullName is required")
        @Size(max = 100, message = "fullName must be at most 100 characters")
        String fullName,

        @NotBlank(message = "email is required")
        @Email(message = "email is not a valid email address")
        @Size(max = 150, message = "email must be at most 150 characters")
        String email,

        // The plain password only travels IN; it is hashed at once and never stored or sent back.
        // Max 72: BCrypt only uses the first 72 bytes, so a longer password would be silently cut.
        @NotBlank(message = "password is required")
        @Size(min = 8, max = 72, message = "password must be 8 to 72 characters")
        String password,

        @Size(max = 30, message = "phone must be at most 30 characters")
        String phone,

        @Size(max = 255, message = "address must be at most 255 characters")
        String address,

        // ----- Only for FOOD_PROVIDER -----
        @Size(max = 150, message = "businessName must be at most 150 characters")
        String businessName,
        ProviderType providerType,
        @Size(max = 50, message = "licenseNumber must be at most 50 characters")
        String licenseNumber,

        // ----- Only for RECIPIENT_ORGANIZATION -----
        @Size(max = 150, message = "organizationName must be at most 150 characters")
        String organizationName,
        OrganizationType organizationType,
        @Size(max = 50, message = "registrationNumber must be at most 50 characters")
        String registrationNumber
) implements java.io.Serializable {
}
