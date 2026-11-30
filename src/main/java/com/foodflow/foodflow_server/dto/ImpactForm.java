package com.foodflow.foodflow_server.dto;

import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * The "Generate impact report" form: a date range.
 * type="date" inputs send text like "2026-11-21"; @DateTimeFormat turns it into a LocalDate.
 * The rules (both filled in, start not after end, end not in the future) are in ImpactReportService.
 */
public class ImpactForm {

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;

    public LocalDate getStartDate() { return startDate; }
    public void setStartDate(LocalDate startDate) { this.startDate = startDate; }

    public LocalDate getEndDate() { return endDate; }
    public void setEndDate(LocalDate endDate) { this.endDate = endDate; }
}
