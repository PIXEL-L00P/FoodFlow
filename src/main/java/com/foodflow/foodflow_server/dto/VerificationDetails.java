package com.foodflow.foodflow_server.dto;

import java.time.LocalDate;

/**
 * The extra details an account WITHOUT a license/registration number gives, so an administrator
 * can check it. Which ones are required depends on the account type
 * (see AccountVerificationService). Fields that don't apply to a type are simply empty.
 */
public record VerificationDetails(
        String nidNumber,        // volunteers: national ID number (format checked only)
        String referenceName,    // volunteers: someone who can confirm them
        String referencePhone,
        String description,      // "what do you do?" (volunteers, other, community groups)
        String eventName,        // event organizers without a license
        LocalDate eventDate,
        String eventVenue
) implements java.io.Serializable {
}
