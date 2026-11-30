package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * One event that counts towards negative marks, or an admin's adjustment (table "mark_event").
 *
 * WHY a table of events (and not just the number): the rules say "from the 5th time in the LAST 30 DAYS".
 * To know that, we must remember WHEN each event happened, so we keep one row per event and count the
 * rows of the last 30 days. It is also the record admins look at (what happened, which claim, who decided).
 * The total (FoodProvider / RecipientOrganization.negativeMarkCount) is kept on the user for fast display.
 *
 * markGiven = true when this event actually cost a mark (e.g. the 5th cancelled approved claim),
 * false when it was still free (1st-4th). For ADMIN_ADDED / ADMIN_REMOVED it is always true.
 */
@Entity
@Table(name = "mark_event", indexes = @Index(name = "idx_mark_event_user_type_time", columnList = "user_id, type, created_at"))
public class MarkEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "mark_event_id")
    private Long markEventId;

    /** The provider or recipient it happened to. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 40)
    private MarkEventType type;

    @Column(nullable = false)
    private boolean markGiven;

    /** The claim it was about (empty for admin adjustments that aren't about one claim). */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "claim_id")
    private DonationClaim claim;

    /** For admin adjustments: which administrator, and their REQUIRED reason. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "admin_id")
    private Administrator admin;

    @Column(length = 400)
    private String note;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /** For JPA only. */
    protected MarkEvent() {
    }

    public MarkEvent(User user, MarkEventType type, boolean markGiven, DonationClaim claim,
                     Administrator admin, String note, LocalDateTime createdAt) {
        this.user = user;
        this.type = type;
        this.markGiven = markGiven;
        this.claim = claim;
        this.admin = admin;
        this.note = note;
        this.createdAt = createdAt;
    }

    public Long getMarkEventId() { return markEventId; }
    public User getUser() { return user; }
    public MarkEventType getType() { return type; }
    public boolean isMarkGiven() { return markGiven; }
    public DonationClaim getClaim() { return claim; }
    public Administrator getAdmin() { return admin; }
    public String getNote() { return note; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
