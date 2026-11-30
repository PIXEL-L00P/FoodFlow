package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.LocalDateTime;

/**
 * One star rating (1-5) that one side of a COMPLETED claim gives the other side. Table "rating".
 *
 * Rules (checked in RatingService): only the two sides of a completed claim; once per claim per side (the unique
 * constraint below makes the database refuse a second one too); any time after completion; never changed later.
 */
@Entity
@Table(name = "rating", uniqueConstraints = @UniqueConstraint(columnNames = {"claim_id", "rater_user_id"}))
public class Rating {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "rating_id")
    private Long ratingId;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "claim_id", nullable = false)
    private DonationClaim claim;

    /** Who gave it. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rater_user_id", nullable = false)
    private User rater;

    /** Who it is about (the OTHER side of the claim). */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rated_user_id", nullable = false)
    private User rated;

    /** 1 to 5. */
    @Column(nullable = false)
    private int stars;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected Rating() {
        // for JPA
    }

    public Rating(DonationClaim claim, User rater, User rated, int stars) {
        this.claim = claim;
        this.rater = rater;
        this.rated = rated;
        this.stars = stars;
        this.createdAt = LocalDateTime.now();
    }

    public Long getRatingId() { return ratingId; }
    public DonationClaim getClaim() { return claim; }
    public User getRater() { return rater; }
    public User getRated() { return rated; }
    public int getStars() { return stars; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
