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
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * One batch of surplus food posted by a food provider (table "food_donation").
 *
 * Main fields besides the food details:
 * - area            : for recipients' "filter by area" (replaces the map)
 * - pickupStartTime : with pickupDeadline it forms the pickup window (e.g. 7 PM - 10 PM)
 * - statusReason    : why the system/admin set the status (e.g. "Less than 2 hours left")
 * - status is an enum (DonationStatus), not a String
 * The actions (createDonation, checkEligibility, ...) live in DonationService, not here:
 * an entity only holds data; business rules belong in the service layer.
 *
 * DonationClaim links to this entity; the claim code reads donations
 * but changes their status only through DonationService.
 */
@Entity
@Table(name = "food_donation")
public class FoodDonation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY) // MariaDB AUTO_INCREMENT gives 1, 2, 3...
    @Column(name = "donation_id")
    private Long donationId;

    /*
     * Which provider posted this donation.
     * @ManyToOne: MANY donations belong to ONE provider.
     * @JoinColumn(name = "provider_id"): the table gets a provider_id column, a FOREIGN KEY to
     *   food_provider.provider_id, so a donation can never point to a provider that doesn't exist.
     * fetch = LAZY: when a donation is loaded, the provider row is NOT loaded until someone calls
     *   getProvider(). Because spring.jpa.open-in-view=false, read the provider inside a service
     *   method (@Transactional) and copy what the page needs into a DTO.
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_id", nullable = false)
    private FoodProvider provider;

    @Column(nullable = false, length = 100)
    private String foodName;                    // e.g. "Chicken biryani"

    // Enums are stored as the constant's name in a VARCHAR column (see the comment in User).
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private FoodType foodType;

    @Column(nullable = false)
    private double quantity;                    // e.g. 40 (with quantityUnit PORTIONS)

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private QuantityUnit quantityUnit;

    // When the food was cooked/prepared. Optional: packaged food may not have one.
    private LocalDateTime preparationTime;

    // After this moment the food is no longer safe. Drives eligibility and expiry.
    @Column(nullable = false)
    private LocalDateTime expiryTime;

    @Column(length = 255)
    private String packagingDetails;            // e.g. "Sealed foil trays"

    @Column(length = 500)
    private String handlingDetails;             // e.g. "Keep refrigerated", allergy notes

    // Area for searching/filtering, e.g. "Dhanmondi". Recipients filter on this.
    @Column(nullable = false, length = 100)
    private String area;

    // Exact place to collect the food, e.g. "House 12, Road 5, Dhanmondi (back gate)".
    @Column(nullable = false, length = 255)
    private String pickupLocation;

    // The pickup window: start and end. The service checks start < deadline < expiryTime.
    @Column(nullable = false)
    private LocalDateTime pickupStartTime;

    @Column(nullable = false)
    private LocalDateTime pickupDeadline;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private DonationStatus status;

    @Column(length = 500)
    private String statusReason;

    // updatable = false: set once when the row is first saved, never changed afterwards.
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /*
     * Which administrator approved or rejected this FLAGGED (NEEDS_REVIEW) donation, and when
     *. Empty for donations nobody had to review.
     * Same idea as User.reviewedByAdmin for accounts: every admin decision is recorded.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_admin_id")
    private Administrator reviewedBy;

    private LocalDateTime reviewedAt;

    /** For JPA only: Hibernate needs an empty constructor to build objects from table rows. */
    protected FoodDonation() {
    }

    /**
     * Creates a new donation with everything the provider types in the form.
     * The status is NOT a parameter: DonationService decides it from the expiry time.
     */
    public FoodDonation(FoodProvider provider, String foodName, FoodType foodType,
                        double quantity, QuantityUnit quantityUnit,
                        LocalDateTime preparationTime, LocalDateTime expiryTime,
                        String packagingDetails, String handlingDetails,
                        String area, String pickupLocation,
                        LocalDateTime pickupStartTime, LocalDateTime pickupDeadline) {
        this.provider = provider;
        this.foodName = foodName;
        this.foodType = foodType;
        this.quantity = quantity;
        this.quantityUnit = quantityUnit;
        this.preparationTime = preparationTime;
        this.expiryTime = expiryTime;
        this.packagingDetails = packagingDetails;
        this.handlingDetails = handlingDetails;
        this.area = area;
        this.pickupLocation = pickupLocation;
        this.pickupStartTime = pickupStartTime;
        this.pickupDeadline = pickupDeadline;
    }

    /** Runs automatically just before the first INSERT (same idea as User.onCreate). */
    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }

    // ---- Getters and setters (all fields are private; no setter for the id or createdAt) ----

    public Long getDonationId() { return donationId; }

    public FoodProvider getProvider() { return provider; }

    public String getFoodName() { return foodName; }
    public void setFoodName(String foodName) { this.foodName = foodName; }

    public FoodType getFoodType() { return foodType; }
    public void setFoodType(FoodType foodType) { this.foodType = foodType; }

    public double getQuantity() { return quantity; }
    public void setQuantity(double quantity) { this.quantity = quantity; }

    public QuantityUnit getQuantityUnit() { return quantityUnit; }
    public void setQuantityUnit(QuantityUnit quantityUnit) { this.quantityUnit = quantityUnit; }

    public LocalDateTime getPreparationTime() { return preparationTime; }
    public void setPreparationTime(LocalDateTime preparationTime) { this.preparationTime = preparationTime; }

    public LocalDateTime getExpiryTime() { return expiryTime; }
    public void setExpiryTime(LocalDateTime expiryTime) { this.expiryTime = expiryTime; }

    public String getPackagingDetails() { return packagingDetails; }
    public void setPackagingDetails(String packagingDetails) { this.packagingDetails = packagingDetails; }

    public String getHandlingDetails() { return handlingDetails; }
    public void setHandlingDetails(String handlingDetails) { this.handlingDetails = handlingDetails; }

    public String getArea() { return area; }
    public void setArea(String area) { this.area = area; }

    public String getPickupLocation() { return pickupLocation; }
    public void setPickupLocation(String pickupLocation) { this.pickupLocation = pickupLocation; }

    public LocalDateTime getPickupStartTime() { return pickupStartTime; }
    public void setPickupStartTime(LocalDateTime pickupStartTime) { this.pickupStartTime = pickupStartTime; }

    public LocalDateTime getPickupDeadline() { return pickupDeadline; }
    public void setPickupDeadline(LocalDateTime pickupDeadline) { this.pickupDeadline = pickupDeadline; }

    public DonationStatus getStatus() { return status; }
    /** Only DonationService should call this (it also sets the matching reason). */
    public void setStatus(DonationStatus status) { this.status = status; }

    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }

    public LocalDateTime getCreatedAt() { return createdAt; }

    public Administrator getReviewedBy() { return reviewedBy; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }

    /** Records the administrator's decision on a flagged donation (who + when). */
    public void markReviewed(Administrator admin, LocalDateTime when) {
        this.reviewedBy = admin;
        this.reviewedAt = when;
    }
}
