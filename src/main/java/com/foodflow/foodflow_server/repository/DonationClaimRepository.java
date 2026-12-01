package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for donation_claim rows. Spring writes the SQL from the method names.
 *
 * A name can follow a link: "DonationProvider" means claim.donation.provider, so
 * findByDonationProvider... finds claims on donations posted by that provider (SQL JOIN).
 *
 * Admin monitoring and reports may READ through it.
 */
public interface DonationClaimRepository extends JpaRepository<DonationClaim, Long> {

    /** "My claims" page: one recipient's claims, newest first. */
    List<DonationClaim> findByRecipientOrderByClaimDateDesc(RecipientOrganization recipient);

    /** Provider's "Claims to review" page: claims on that provider's donations with a status (e.g. PENDING). */
    List<DonationClaim> findByDonationProviderAndStatusOrderByPickupScheduleAsc(FoodProvider provider, ClaimStatus status);

    /** The same for several statuses at once (the provider's list of claims that still need something). */
    List<DonationClaim> findByDonationProviderAndStatusInOrderByPickupScheduleAsc(FoodProvider provider,
                                                                                 Collection<ClaimStatus> statuses);

    /** All claims with one status (the 5-minute job reads the PENDING ones and checks each answer deadline). */
    List<DonationClaim> findByStatus(ClaimStatus status);

    /**
     * For the 24-hour pickup confirmation check: claims in these statuses whose confirmation window was not
     * looked at yet (confirmationCheckedAt is still empty). The job then keeps only those whose window is over.
     */
    List<DonationClaim> findByStatusInAndConfirmationCheckedAtIsNull(Collection<ClaimStatus> statuses);

    /** All claims on one donation (e.g. to check whether it already has an active claim). */
    List<DonationClaim> findByDonation(FoodDonation donation);

    /** True if the donation has a claim in one of these statuses (e.g. PENDING or APPROVED). */
    boolean existsByDonationAndStatusIn(FoodDonation donation, Collection<ClaimStatus> statuses);

    /**
     * For the 5-minute claim time job:
     * - PENDING claims whose pickup time has passed  -> auto-cancel (provider did not respond)
     * - APPROVED claims whose pickup time + 30 min has passed -> MISSED
     */
    List<DonationClaim> findByStatusAndPickupScheduleBefore(ClaimStatus status, LocalDateTime time);
}
