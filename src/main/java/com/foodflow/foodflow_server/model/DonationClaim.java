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
 * A recipient organization's request to collect a donation (table "donation_claim").
 *
 * Main fields besides the links and times:
 * - statusReason           : e.g. the provider's rejection reason, or "The provider did not respond in time"
 * - urgent + urgentReason  : the "This is urgent" tick box and its short note, for a pickup time
 *                            OUTSIDE the provider's pickup window (still before expiry)
 * - status is an enum (ClaimStatus), not a String
 * The actions (submitClaim, approveClaim, markAsCollected, ...) live in ClaimService.
 *
 * Link to the certificate (1 completed claim : 0..1 certificate): the FoodProviderCertificate
 * table will hold a claim_id foreign key pointing here, so this table needs no column for it.
 *
 */
@Entity
@Table(name = "donation_claim")
public class DonationClaim {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "claim_id")
    private Long claimId;

    /*
     * The donation being claimed. MANY claims can point to ONE donation,
     * e.g. one rejected claim and then an approved one. Foreign key donation_id -> food_donation.
     * LAZY: read it inside a @Transactional service method (open-in-view is off).
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "donation_id", nullable = false)
    private FoodDonation donation;

    /*
     * The recipient organization that submitted the claim.
     * Foreign key organization_id -> recipient_organization (same role-specific name as elsewhere).
     */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "organization_id", nullable = false)
    private RecipientOrganization recipient;

    // When the claim was submitted. Set automatically on the first save.
    @Column(nullable = false, updatable = false)
    private LocalDateTime claimDate;

    // How much of the donation the recipient asks for (same unit as the donation).
    // Whether a claim may ask for LESS than the whole donation is decided in ClaimService
    // (a claim takes the whole donation).
    @Column(nullable = false)
    private double requestedQuantity;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ClaimStatus status;

    @Column(length = 500)
    private String statusReason;

    // The pickup time the recipient chose. Normally inside the donation's pickup window;
    // outside it only when urgent = true. Always before the donation's expiry time.
    @Column(nullable = false)
    private LocalDateTime pickupSchedule;

    // The "This is urgent" tick box. A primitive boolean is never null: false unless ticked.
    @Column(nullable = false)
    private boolean urgent;

    // Short note explaining the urgency, e.g. "Shelter dinner at 6 PM, 40 children". Required when urgent.
    @Column(length = 300)
    private String urgentReason;

    // When the pickup was recorded (claim becomes COLLECTED). Empty until then.
    private LocalDateTime collectionTime;

    // When the recipient confirmed receiving the food. Empty until then.
    private LocalDateTime receiptTime;

    // Pickup cross-confirmation (business rule): on an APPROVED claim BOTH sides can press "Confirm pickup" until
    // 24 hours after the scheduled pickup time. Each column is empty until that side confirms. The FIRST
    // confirmation makes the claim COLLECTED (collectionTime); the page shows who confirmed.
    private LocalDateTime recipientConfirmedAt;

    private LocalDateTime providerConfirmedAt;

    // Set by ClaimTimeJob once the 24-hour confirmation window has been looked at (so a "missed confirmation"
    // is counted only ONCE per claim). Empty while the window is still open / not yet checked.
    private LocalDateTime confirmationCheckedAt;

    /** For JPA only. */
    protected DonationClaim() {
    }

    /**
     * Creates a new claim with what the recipient chose on the claim form.
     * The status is not a parameter: ClaimService sets it (PENDING on submit).
     */
    public DonationClaim(FoodDonation donation, RecipientOrganization recipient, double requestedQuantity,
                         LocalDateTime pickupSchedule, boolean urgent, String urgentReason) {
        this.donation = donation;
        this.recipient = recipient;
        this.requestedQuantity = requestedQuantity;
        this.pickupSchedule = pickupSchedule;
        this.urgent = urgent;
        this.urgentReason = urgentReason;
    }

    @PrePersist
    void onCreate() {
        claimDate = LocalDateTime.now();
    }

    // ---- Getters and setters (no setter for the id, claimDate, donation or recipient) ----

    public Long getClaimId() { return claimId; }

    public FoodDonation getDonation() { return donation; }

    public RecipientOrganization getRecipient() { return recipient; }

    public LocalDateTime getClaimDate() { return claimDate; }

    public double getRequestedQuantity() { return requestedQuantity; }
    public void setRequestedQuantity(double requestedQuantity) { this.requestedQuantity = requestedQuantity; }

    public ClaimStatus getStatus() { return status; }
    public void setStatus(ClaimStatus status) { this.status = status; }

    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }

    public LocalDateTime getPickupSchedule() { return pickupSchedule; }
    public void setPickupSchedule(LocalDateTime pickupSchedule) { this.pickupSchedule = pickupSchedule; }

    public boolean isUrgent() { return urgent; }
    public void setUrgent(boolean urgent) { this.urgent = urgent; }

    public String getUrgentReason() { return urgentReason; }
    public void setUrgentReason(String urgentReason) { this.urgentReason = urgentReason; }

    public LocalDateTime getCollectionTime() { return collectionTime; }
    public void setCollectionTime(LocalDateTime collectionTime) { this.collectionTime = collectionTime; }

    public LocalDateTime getReceiptTime() { return receiptTime; }
    public void setReceiptTime(LocalDateTime receiptTime) { this.receiptTime = receiptTime; }

    public LocalDateTime getRecipientConfirmedAt() { return recipientConfirmedAt; }
    public void setRecipientConfirmedAt(LocalDateTime recipientConfirmedAt) { this.recipientConfirmedAt = recipientConfirmedAt; }

    public LocalDateTime getProviderConfirmedAt() { return providerConfirmedAt; }
    public void setProviderConfirmedAt(LocalDateTime providerConfirmedAt) { this.providerConfirmedAt = providerConfirmedAt; }

    public LocalDateTime getConfirmationCheckedAt() { return confirmationCheckedAt; }
    public void setConfirmationCheckedAt(LocalDateTime confirmationCheckedAt) { this.confirmationCheckedAt = confirmationCheckedAt; }
}
