package com.foodflow.foodflow_server.dto;

import java.util.List;

/** One full report for the page: the totals plus the line-by-line distributions. */
public record ImpactReportView(Long id,
                               String organizationName,
                               String period,
                               String generatedAt,
                               int distributionCount,
                               int totalPeopleServed,
                               String quantitySummary,
                               List<ImpactLine> lines) {
}
