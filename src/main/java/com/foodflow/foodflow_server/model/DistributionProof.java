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
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * The photo the recipient uploads as proof of the distribution (table "distribution_proof").
 * The file itself lives in the uploads/proofs/ folder; this table keeps only its path.
 * An administrator verifies it (part 10). The result affects ONLY the recipient's reputation,
 * never the provider's certificate (business rule).
 *
 */
@Entity
@Table(name = "distribution_proof")
public class DistributionProof {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "proof_id")
    private Long proofId;

    // The distribution this photo proves. unique = one proof per record.
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "distribution_id", nullable = false, unique = true)
    private DistributionRecord record;

    // Where the photo is, relative to the uploads folder, e.g. "proofs/3f2a....jpg".
    @Column(nullable = false, length = 255)
    private String filePath;

    // The name the user's file had (shown to the administrator).
    @Column(length = 255)
    private String originalName;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private ProofStatus status;

    // The administrator who verified or rejected it, and when. Empty while PENDING.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by_admin_id")
    private Administrator verifiedByAdmin;

    private LocalDateTime verifiedAt;

    // Why it was rejected (required when rejecting). Empty otherwise.
    @Column(length = 500)
    private String statusReason;

    @Column(nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    /** For JPA only. */
    protected DistributionProof() {
    }

    /** A new proof always starts PENDING. */
    public DistributionProof(DistributionRecord record, String filePath, String originalName) {
        this.record = record;
        this.filePath = filePath;
        this.originalName = originalName;
        this.status = ProofStatus.PENDING;
    }

    @PrePersist
    void onCreate() {
        uploadedAt = LocalDateTime.now();
    }

    public Long getProofId() { return proofId; }
    public DistributionRecord getRecord() { return record; }
    public String getFilePath() { return filePath; }
    public String getOriginalName() { return originalName; }

    public ProofStatus getStatus() { return status; }
    public void setStatus(ProofStatus status) { this.status = status; }

    public Administrator getVerifiedByAdmin() { return verifiedByAdmin; }
    public void setVerifiedByAdmin(Administrator verifiedByAdmin) { this.verifiedByAdmin = verifiedByAdmin; }

    public LocalDateTime getVerifiedAt() { return verifiedAt; }
    public void setVerifiedAt(LocalDateTime verifiedAt) { this.verifiedAt = verifiedAt; }

    public String getStatusReason() { return statusReason; }
    public void setStatusReason(String statusReason) { this.statusReason = statusReason; }

    public LocalDateTime getUploadedAt() { return uploadedAt; }
}
