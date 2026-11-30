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
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * A problem one side reports about a claim.
 *
 * The flow: the provider OR the recipient of a claim reports it (description + optional photo) ->
 * the OTHER side may write one reply -> an administrator reads both, the claim timeline and the users'
 * history (and may phone them), writes the resolution notes and may add or remove a negative mark
 * (e.g. a no-show). Rows are never deleted: they are the record of what was decided.
 *
 * Links (foreign keys): claim_id -> donation_claim, reported_by_user_id / other_user_id -> users,
 * resolved_by_admin_id -> administrator.
 */
@Entity
@Table(name = "dispute")
public class Dispute {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "dispute_id")
    private Long disputeId;

    /** The claim the dispute is about. MANY disputes can point to one claim (but only one OPEN at a time). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false)
    private DonationClaim claim;

    /** Who reported it: the claim's provider or its recipient. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reported_by_user_id", nullable = false)
    private User reportedBy;

    /** The other side of the claim, who may reply. Saved, so the page doesn't have to work it out each time. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "other_user_id", nullable = false)
    private User otherParty;

    @Column(nullable = false, length = 1000)
    private String description;

    /** The optional photo: only the path is stored; the file is in uploads/disputes/. */
    @Column(length = 255)
    private String photoPath;

    @Column(length = 255)
    private String photoOriginalName;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** The other side's ONE reply (empty until they write it). */
    @Column(length = 1000)
    private String reply;

    private LocalDateTime repliedAt;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private DisputeStatus status = DisputeStatus.OPEN;

    /** The administrator's decision, in words (REQUIRED to resolve). */
    @Column(length = 1000)
    private String resolutionNotes;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "resolved_by_admin_id")
    private Administrator resolvedBy;

    private LocalDateTime resolvedAt;

    /** For JPA only. */
    protected Dispute() {
    }

    public Dispute(DonationClaim claim, User reportedBy, User otherParty, String description,
                   String photoPath, String photoOriginalName, LocalDateTime createdAt) {
        this.claim = claim;
        this.reportedBy = reportedBy;
        this.otherParty = otherParty;
        this.description = description;
        this.photoPath = photoPath;
        this.photoOriginalName = photoOriginalName;
        this.createdAt = createdAt;
    }

    public void addReply(String reply, LocalDateTime when) {
        this.reply = reply;
        this.repliedAt = when;
    }

    public void resolve(String notes, Administrator admin, LocalDateTime when) {
        this.status = DisputeStatus.RESOLVED;
        this.resolutionNotes = notes;
        this.resolvedBy = admin;
        this.resolvedAt = when;
    }

    public Long getDisputeId() { return disputeId; }
    public DonationClaim getClaim() { return claim; }
    public User getReportedBy() { return reportedBy; }
    public User getOtherParty() { return otherParty; }
    public String getDescription() { return description; }
    public String getPhotoPath() { return photoPath; }
    public String getPhotoOriginalName() { return photoOriginalName; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public String getReply() { return reply; }
    public LocalDateTime getRepliedAt() { return repliedAt; }
    public DisputeStatus getStatus() { return status; }
    public String getResolutionNotes() { return resolutionNotes; }
    public Administrator getResolvedBy() { return resolvedBy; }
    public LocalDateTime getResolvedAt() { return resolvedAt; }
}
