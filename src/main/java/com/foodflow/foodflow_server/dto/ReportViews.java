package com.foodflow.foodflow_server.dto;

import java.util.List;

/**
 * The read-only objects for "Monitoring" and "System reports", kept together in one file.
 * Pages never get entities; these hold only ready-to-show text and numbers.
 */
public final class ReportViews {

    private ReportViews() {
    }

    /**
     * One line of a count table, e.g. ("AVAILABLE", "Available", 12).
     * @param key the status NAME, for choosing the badge colour on the page
     */
    public record Count(String key, String label, long count) {
    }

    /** An amount of food, already formatted, e.g. ("kg", "5.5"): decimals are kept (2.5 kg + 3 kg = 5.5 kg). */
    public record Amount(String label, String value) {
    }

    /** One line of a "top" list, e.g. ("Rice House", 7). */
    public record Ranked(String name, long count) {
    }

    public record MonitorDonation(Long donationId, String foodName, String providerName, String area,
                                  String status, String statusLabel, String expiry, String postedAt) {
    }

    public record MonitorClaim(Long claimId, String foodName, String recipientName, String providerName,
                               String status, String statusLabel, String pickupAt, String claimedAt) {
    }

    /**
     * Monitoring overview: what is happening NOW.
     * @param flaggedDonations / openDisputes / flaggedAccounts the "needs attention" numbers
     */
    public record Monitoring(List<Count> donationsByStatus, List<Count> claimsByStatus,
                             long flaggedDonations, long openDisputes, long flaggedAccounts,
                             List<MonitorDonation> recentDonations, List<MonitorClaim> recentClaims) {
    }

    /**
     * System report for a date range (counts of what HAPPENED between from and to).
     * @param fromValue / toValue the dates in the form boxes ("2026-11-01")
     * @param quantities total quantity posted per unit, e.g. ("kg", "5.5")
     */
    public record SystemReport(String fromValue, String toValue, String rangeText,
                               long providers, long recipients, long accountsWaiting,
                               long donationsPosted, List<Count> donationsByStatus, List<Count> donationsByType,
                               List<Amount> quantities,
                               long claimsSubmitted, long claimsCompleted, String completionRate,
                               long certificatesIssued, long disputesOpened, long disputesResolved, long marksGiven,
                               List<Ranked> topProviders, List<Ranked> topAreas) {
    }
}
