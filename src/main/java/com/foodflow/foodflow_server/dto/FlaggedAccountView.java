package com.foodflow.foodflow_server.dto;

/**
 * Everything an administrator sees about ONE account waiting for review.
 * Built by AdminAccountService from the entity; only administrator pages ever receive it
 * (it contains the NID number, which no other page may show). Never the password hash.
 * Texts are ready to print (dates already formatted, labels instead of enum names).
 */
public record FlaggedAccountView(
        Long userId,
        String roleLabel,          // "Food provider" / "Recipient"
        String typeLabel,          // e.g. "Volunteer", "Event organizer"
        String typeName,           // the enum name, e.g. "VOLUNTEER" (to choose the right verification link)
        String name,               // business / organization / volunteer name
        String contactName,        // the person who registered
        String email,
        String phone,
        String address,
        String number,             // license or registration number (may be empty)
        String numberLabel,        // "Trade license number" / "Registration number"
        String nidNumber,
        String referenceName,
        String referencePhone,
        String note,               // "what do you do?"
        String eventName,
        String eventDate,
        String eventVenue,
        boolean hasDocument,
        String documentName,
        String reason,             // why the system flagged it
        String registeredAt,
        long waitingHours          // how long it has been waiting
) {
}
