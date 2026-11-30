package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * The recipient's report of giving the food out to people (table "distribution_record").
 * One completed claim has at most ONE record. The impact report adds up these records
 * (people served, quantity distributed).
 *
 */
@Entity
@Table(name = "distribution_record")
public class DistributionRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "distribution_id")
    private Long distributionId;

    // The completed claim whose food was given out. unique = the database refuses a second record for it.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false, unique = true)
    private DonationClaim claim;

    // When the food was given out.
    @Column(nullable = false)
    private LocalDateTime distributionTime;

    // How many people received food.
    @Column(nullable = false)
    private int peopleServed;

    // How much was given out (same unit as the donation).
    @Column(nullable = false)
    private double quantityDistributed;

    @Column(length = 500)
    private String notes;

    // When the record was saved. Set automatically on the first save.
    @Column(nullable = false, updatable = false)
    private LocalDateTime recordedAt;

    /** For JPA only. */
    protected DistributionRecord() {
    }

    public DistributionRecord(DonationClaim claim, LocalDateTime distributionTime, int peopleServed,
                              double quantityDistributed, String notes) {
        this.claim = claim;
        this.distributionTime = distributionTime;
        this.peopleServed = peopleServed;
        this.quantityDistributed = quantityDistributed;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        recordedAt = LocalDateTime.now();
    }

    public Long getDistributionId() { return distributionId; }
    public DonationClaim getClaim() { return claim; }
    public LocalDateTime getDistributionTime() { return distributionTime; }
    public int getPeopleServed() { return peopleServed; }
    public double getQuantityDistributed() { return quantityDistributed; }
    public String getNotes() { return notes; }
    public LocalDateTime getRecordedAt() { return recordedAt; }
}
