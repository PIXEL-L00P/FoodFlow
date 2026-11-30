package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

/**
 * One message the SYSTEM sends to one user at a key event (table "notification"), e.g.
 * "Your account was approved", "Your claim was rejected: ...". Business rule "Notifications".
 * Nobody types notifications by hand: every one is created by NotificationService.notify(...).
 *
 * Read or unread: readAt is empty (NULL) until the user marks it as read. Storing WHEN (not just
 * true/false) costs nothing extra and also tells us when it was read.
 *
 * The index on (user_id, read_at) makes "how many unread notifications does this user have?" fast,
 * because that small question is asked on every page (the number next to "Notifications").
 */
@Entity
@Table(name = "notification", indexes = @Index(name = "idx_notification_user_read", columnList = "user_id, read_at"))
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "notification_id")
    private Long notificationId;

    /** Who receives it: any user (provider, recipient or administrator). Foreign key user_id -> users. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /** NULL = unread. */
    private LocalDateTime readAt;

    /** For JPA only. */
    protected Notification() {
    }

    public Notification(User user, String message, LocalDateTime now) {
        this.user = user;
        this.message = message;
        this.createdAt = now;
    }

    public void markRead(LocalDateTime now) {
        if (readAt == null) {
            readAt = now;
        }
    }

    public boolean isRead() {
        return readAt != null;
    }

    public Long getNotificationId() { return notificationId; }
    public User getUser() { return user; }
    public String getMessage() { return message; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public LocalDateTime getReadAt() { return readAt; }
}
