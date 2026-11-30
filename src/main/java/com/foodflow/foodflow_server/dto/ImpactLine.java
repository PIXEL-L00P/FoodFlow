package com.foodflow.foodflow_server.dto;

/** One distribution inside a report (a table row on the page and a line in the CSV file). */
public record ImpactLine(String foodName,
                         String providerName,
                         String distributedAt,   // e.g. "19 Nov 2026, 7:30 PM"
                         int peopleServed,
                         String quantity,        // e.g. "35 portions"
                         String proofStatus,     // Waiting / Verified / Rejected
                         String notes) {         // empty text when none
}
