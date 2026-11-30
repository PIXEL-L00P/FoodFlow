package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * The recipient's check of the food after pickup (table "food_inspection").
 * One claim has at most ONE inspection; saving it completes the claim (see InspectionService).
 *
 */
@Entity
@Table(name = "food_inspection")
public class FoodInspection {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "inspection_id")
    private Long inspectionId;

    /*
     * The claim that was inspected. @OneToOne + unique = the database itself refuses a second
     * inspection for the same claim (foreign key claim_id -> donation_claim.claim_id).
     */
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false, unique = true)
    private DonationClaim claim;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private FoodCondition foodCondition;

    // Optional note, e.g. "Two trays were slightly cold".
    @Column(length = 500)
    private String notes;

    // When the inspection was recorded. Set automatically on the first save.
    @Column(nullable = false, updatable = false)
    private LocalDateTime inspectionTime;

    /** For JPA only. */
    protected FoodInspection() {
    }

    public FoodInspection(DonationClaim claim, FoodCondition foodCondition, String notes) {
        this.claim = claim;
        this.foodCondition = foodCondition;
        this.notes = notes;
    }

    @PrePersist
    void onCreate() {
        inspectionTime = LocalDateTime.now();
    }

    public Long getInspectionId() { return inspectionId; }

    public DonationClaim getClaim() { return claim; }

    public FoodCondition getFoodCondition() { return foodCondition; }

    public String getNotes() { return notes; }

    public LocalDateTime getInspectionTime() { return inspectionTime; }
}
