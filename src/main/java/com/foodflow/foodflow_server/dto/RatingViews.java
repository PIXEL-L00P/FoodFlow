package com.foodflow.foodflow_server.dto;

/**
 * Small read-only views for the ratings pages (records = short classes that only hold values).
 * Pages get these, never the Rating entity.
 */
public final class RatingViews {

    private RatingViews() {
    }

    /** A completed claim the user can still rate. */
    public record ToRate(Long claimId, String foodName, String otherName, String otherRole, String claimDate) {
    }

    /** A rating the user gave or received (on "My ratings"). */
    public record Line(int stars, String otherName, String foodName, String createdAt) {
    }

    /**
     * The ratings part of a public profile.
     * @param average e.g. 4.3, or null when there are no ratings
     */
    public record Summary(Double average, long count) {
        public String averageText() {
            return average == null ? null : String.format(java.util.Locale.ENGLISH, "%.1f", average);
        }
    }
}
