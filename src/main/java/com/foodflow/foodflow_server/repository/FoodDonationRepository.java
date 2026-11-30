package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodProvider;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for food_donation rows.
 *
 * Extending JpaRepository<FoodDonation, Long> gives save, findById, findAll, delete... for free.
 * The methods below are "derived queries": Spring reads the method NAME and writes the SQL.
 *   findByStatusAndExpiryTimeAfter(...)  ->  WHERE status = ? AND expiry_time > ?
 *
 * Used by the donation, search and report services.
 */
public interface FoodDonationRepository extends JpaRepository<FoodDonation, Long> {

    /** Donation history: one provider's donations, newest first. */
    List<FoodDonation> findByProviderOrderByCreatedAtDesc(FoodProvider provider);

    /**
     * For recipients' search: donations with this status that expire AFTER the given time.
     * Call it with AVAILABLE and (now + minimum hours from the eligibility rule), so donations with
     * 2 hours or less left are hidden. Soonest-expiring first, so food about to expire is seen first.
     */
    List<FoodDonation> findByStatusAndExpiryTimeAfterOrderByExpiryTimeAsc(DonationStatus status, LocalDateTime time);

    /**
     * For the expiry job: donations in any of these statuses whose expiry time is already past.
     * Called with [AVAILABLE, NEEDS_REVIEW] and now.
     */
    List<FoodDonation> findByStatusInAndExpiryTimeBefore(Collection<DonationStatus> statuses, LocalDateTime time);

    /** For the admin "Flagged donations" page: e.g. all NEEDS_REVIEW donations, oldest first. */
    List<FoodDonation> findByStatusOrderByCreatedAtAsc(DonationStatus status);

    /** The number on the admin dashboard ("3 donations waiting for review"). */
    long countByStatus(DonationStatus status);

    /** Public profile: how many of this provider's donations are in a status (e.g. COMPLETED). */
    long countByProvider_UserIdAndStatus(Long providerId, DonationStatus status);

    /** Public profile: the areas this provider has posted food in, A to Z (only the area, never the address). */
    @org.springframework.data.jpa.repository.Query("select distinct d.area from FoodDonation d where d.provider.userId = :id order by d.area")
    List<String> findAreasOfProvider(@org.springframework.data.repository.query.Param("id") Long providerId);

    /** Monitoring: the newest donations on the whole website. */
    List<FoodDonation> findTop20ByOrderByCreatedAtDesc();

    /** System reports: every donation posted in a date range (from inclusive, to exclusive). */
    List<FoodDonation> findByCreatedAtGreaterThanEqualAndCreatedAtLessThan(LocalDateTime from, LocalDateTime to);
}
