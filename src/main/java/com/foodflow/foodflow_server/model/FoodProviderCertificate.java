package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * A thank-you certificate the SYSTEM issues to a food provider for one COMPLETED claim
 *.
 * Providers never request certificates.
 *
 * Links:
 * - claim    : the completed DonationClaim. @OneToOne + unique = ONE claim has AT MOST ONE certificate
 *             ; the database itself refuses a second one for the same claim.
 * - provider : the FoodProvider who receives it (foreign key provider_id, the role-specific name).
 *
 * The certificate also keeps a COPY of what it is for (food, quantity, recipient, date). A certificate is a
 * record of something that happened: it must still read the same if a name is edited later.
 * Distribution proof has NO effect on certificates (business rule): it only affects the recipient.
 */
@Entity
@Table(name = "food_provider_certificate")
public class FoodProviderCertificate {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "certificate_id")
    private Long certificateId;

    /** A readable number printed on the certificate, e.g. "FF-2026-000012". */
    @Column(nullable = false, unique = true, length = 30)
    private String certificateNumber;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false, unique = true)
    private DonationClaim claim;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "provider_id", nullable = false)
    private FoodProvider provider;

    @Column(nullable = false)
    private LocalDateTime issuedAt;

    // ---- the copy of what the certificate is for (see the class comment) ----
    @Column(nullable = false, length = 150)
    private String providerName;

    @Column(nullable = false, length = 100)
    private String foodName;

    @Column(nullable = false, length = 60)
    private String quantity;               // already readable, e.g. "40 portions"

    @Column(nullable = false, length = 150)
    private String recipientName;

    @Column(nullable = false)
    private LocalDateTime completedAt;     // when the food was handed over (the claim's collection time)

    /** For JPA only. */
    protected FoodProviderCertificate() {
    }

    public FoodProviderCertificate(DonationClaim claim, FoodProvider provider, String providerName, String foodName,
                                   String quantity, String recipientName, LocalDateTime completedAt,
                                   LocalDateTime issuedAt) {
        this.claim = claim;
        this.provider = provider;
        this.providerName = providerName;
        this.foodName = foodName;
        this.quantity = quantity;
        this.recipientName = recipientName;
        this.completedAt = completedAt;
        this.issuedAt = issuedAt;
        // Temporary unique placeholder; CertificateService sets the real number right after the id exists.
        this.certificateNumber = "PENDING-" + System.nanoTime();
    }

    /** The real number can only be made once the database has given the row its id. */
    public void assignNumber(String number) {
        this.certificateNumber = number;
    }

    public Long getCertificateId() { return certificateId; }
    public String getCertificateNumber() { return certificateNumber; }
    public DonationClaim getClaim() { return claim; }
    public FoodProvider getProvider() { return provider; }
    public LocalDateTime getIssuedAt() { return issuedAt; }
    public String getProviderName() { return providerName; }
    public String getFoodName() { return foodName; }
    public String getQuantity() { return quantity; }
    public String getRecipientName() { return recipientName; }
    public LocalDateTime getCompletedAt() { return completedAt; }
}
