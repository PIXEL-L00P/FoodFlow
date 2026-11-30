package com.foodflow.foodflow_server.dto;

/**
 * What the donation DETAILS page shows for ONE donation (display-ready text only).
 * Like DonationCard, it is a DTO: the page never touches the FoodDonation entity.
 *
 * It has NO phone number and no email of the provider: contact details stay hidden until a claim
 * is APPROVED (business rule "Contact after approval").
 */
public record DonationDetails(Long id,
                              String foodName,
                              String quantity,          // e.g. "40 portions"
                              String foodType,          // friendly label
                              String providerName,
                              String area,
                              String pickupLocation,    // the exact place to collect
                              String pickupWindow,      // e.g. "19 Nov, 7:00 PM - 10:00 PM"
                              String expiry,            // e.g. "19 Nov, 11:30 PM"
                              String preparedAt,        // null when the provider left it empty
                              String packagingDetails,  // null when empty
                              String handlingDetails,   // null when empty
                              String activityLabel,     // how recently the provider was active, e.g. "Active this week"
                              String activityBadge) {   // CSS class for that label
}
