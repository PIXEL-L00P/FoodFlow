package com.foodflow.foodflow_server.model;

/**
 * What kind of food provider an account is.
 *
 * There could be four provider SUBCLASSES (EventOrganizer, CateringService,
 * RestaurantHotelCafe, OtherFoodProvider). To keep the code simple, we store that
 * difference as one value in a "provider_type" column instead of four extra tables.
 * VOLUNTEER is for (individual volunteers who donate food).
 *
 * The label is the text shown on the registration pages; the database stores the name.
 * What each type must provide is decided in AccountVerificationService.
 */
public enum ProviderType {
    RESTAURANT_HOTEL_CAFE("Restaurant, hotel, or café"),
    CATERING_SERVICE("Catering service"),
    EVENT_ORGANIZER("Event organizer"),
    /** An individual volunteer: no license; NID + a reference, reviewed by an administrator. */
    VOLUNTEER("Volunteer"),
    /** Anything else: a description + a supporting document, reviewed by an administrator. */
    OTHER("Other");

    private final String label;

    ProviderType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
