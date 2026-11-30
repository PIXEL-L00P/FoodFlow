package com.foodflow.foodflow_server.dto;

/** One line of the "My reports" list (display-ready text only). */
public record ImpactReportRow(Long id,
                              String period,          // e.g. "1 Nov 2026 to 21 Nov 2026"
                              String generatedAt,
                              int distributionCount,
                              int totalPeopleServed,
                              String quantitySummary) {
}
