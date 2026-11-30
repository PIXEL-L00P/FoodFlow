package com.foodflow.foodflow_server.dto;

import java.util.List;

/**
 * What OTHER logged-in users may see about a food provider or recipient organization (/profiles/{id}).
 * Only safe facts. Contact details (contact person, phone, email) appear ONLY when the account chose to show them
 * on My profile; the address, NID and license number never appear.
 *
 * @param name             the business or organization name
 * @param roleLabel        "Food provider" / "Recipient organization"
 * @param categoryLabel    the category chosen at registration, e.g. "Volunteer" (same label as My profile)
 * @param activity         the same activity label used everywhere ("Active this week", ...)
 * @param penalizedMissedConfirmations missed pickup confirmations that COST a mark in the last windowDays days
 *                         (the free ones stay private on My profile)
 * @param provider         true for a food provider (then the provider facts are filled), false for a recipient
 * @param donationsCompleted provider: donations that reached a recipient
 * @param certificates     provider: certificates issued
 * @param areas            provider: the areas they posted food in (area only, never the address)
 * @param pickupsCompleted recipient: completed claims
 * @param verifiedReports  recipient: distribution proofs an administrator verified
 * @param reputationScore  recipient: the reputation score (raised by verified proofs)
 * @param contactName      the full name, or null unless ticked on My profile (same for phone and email, each on its own)
 * @param ratings          the ratings part (average and count)
 * @param own              true when the viewer is looking at their own profile
 */
public record PublicProfileView(Long userId, String name, String roleLabel, String categoryLabel,
                                String memberSince, ActivityLabel activity,
                                long penalizedMissedConfirmations, int windowDays,
                                boolean provider, long donationsCompleted, long certificates, List<String> areas,
                                long pickupsCompleted, long verifiedReports, int reputationScore,
                                String contactName, String phone, String email,
                                RatingViews.Summary ratings, boolean own) {
}
