package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A recipient's impact report for a date range (table "impact_report").
 * It keeps the TOTALS that were true when the report was generated, from the recipient's
 * distribution records inside the range. The line-by-line list is not stored: it is read again
 * from the distribution records when the report is shown or exported.
 *
 */
@Entity
@Table(name = "impact_report")
public class ImpactReport {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "report_id")
    private Long reportId;

    // The recipient organization that generated it. MANY reports belong to ONE recipient.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private RecipientOrganization recipient;

    // The date range (both days included).
    @Column(nullable = false)
    private LocalDate startDate;

    @Column(nullable = false)
    private LocalDate endDate;

    // Totals from the distribution records in the range.
    @Column(nullable = false)
    private int distributionCount;

    @Column(nullable = false)
    private int totalPeopleServed;

    // Quantities cannot be added across units (portions + kg), so they are one text per unit,
    // e.g. "120 portions, 35 kg". Empty range = "0".
    @Column(nullable = false, length = 255)
    private String quantitySummary;

    @Column(nullable = false, updatable = false)
    private LocalDateTime generatedAt;

    /** For JPA only. */
    protected ImpactReport() {
    }

    public ImpactReport(RecipientOrganization recipient, LocalDate startDate, LocalDate endDate,
                        int distributionCount, int totalPeopleServed, String quantitySummary) {
        this.recipient = recipient;
        this.startDate = startDate;
        this.endDate = endDate;
        this.distributionCount = distributionCount;
        this.totalPeopleServed = totalPeopleServed;
        this.quantitySummary = quantitySummary;
    }

    @PrePersist
    void onCreate() {
        generatedAt = LocalDateTime.now();
    }

    public Long getReportId() { return reportId; }
    public RecipientOrganization getRecipient() { return recipient; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public int getDistributionCount() { return distributionCount; }
    public int getTotalPeopleServed() { return totalPeopleServed; }
    public String getQuantitySummary() { return quantitySummary; }
    public LocalDateTime getGeneratedAt() { return generatedAt; }
}
