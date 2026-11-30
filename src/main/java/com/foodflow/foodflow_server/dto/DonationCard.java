package com.foodflow.foodflow_server.dto;

/**
 * What the search page shows for ONE donation (a "card").
 * Pages get DTOs, never entities: this record has only display-ready text, so the page never
 * touches the FoodDonation entity or its provider (and no private data like the provider's phone).
 *
 * Built by SearchService from a real FoodDonation row.
 */
public record DonationCard(Long id,
                           String foodName,
                           String quantity,      // e.g. "40 portions"
                           String area,
                           String foodType,      // the friendly label, e.g. "Cooked meal"
                           String providerName,  // business name of the provider
                           String pickupWindow,  // e.g. "19 Nov, 7:00 PM - 10:00 PM"
                           String expiry,        // e.g. "19 Nov, 11:30 PM"
                           String activityLabel, // how recently the provider was active, e.g. "Active this week"
                           String activityBadge, // CSS class for that label
                           boolean requested) {  // true while a PENDING claim is waiting: another recipient asked first
}
