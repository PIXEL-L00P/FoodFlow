package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * READ-ONLY look-ups of claims for disputes, monitoring and reports.
 *
 * Why a separate interface instead of adding methods to DonationClaimRepository: that repository belongs to
 * the claim feature. Spring Data allows several
 * repositories for the same entity. Extending the small "Repository" (not JpaRepository) gives NO save or
 * delete methods at all, so this one can only read.
 */
public interface ClaimLookupRepository extends Repository<DonationClaim, Long> {

    Optional<DonationClaim> findById(Long claimId);

    /** Claims a user can dispute: as the recipient, or as the provider of the donation; newest first. */
    @Query("select c from DonationClaim c where (c.recipient.userId = :userId or c.donation.provider.userId = :userId) "
            + "and c.status <> :excluded order by c.claimDate desc")
    List<DonationClaim> findForParty(@Param("userId") Long userId, @Param("excluded") ClaimStatus excluded);

    /** Public profile: how many of this recipient's claims are in a status (e.g. COMPLETED). */
    long countByRecipient_UserIdAndStatus(Long recipientId, ClaimStatus status);

    /** Ratings: a user's claims in one status, as the recipient OR as the provider; newest first. */
    @Query("select c from DonationClaim c where (c.recipient.userId = :userId or c.donation.provider.userId = :userId) "
            + "and c.status = :status order by c.claimDate desc")
    List<DonationClaim> findForPartyWithStatus(@Param("userId") Long userId, @Param("status") ClaimStatus status);

    /** Monitoring: how many claims are in each status right now. */
    long countByStatus(ClaimStatus status);

    /** Monitoring: the newest claims on the whole website. */
    List<DonationClaim> findTop20ByOrderByClaimDateDesc();

    /** System reports: every claim submitted in a date range (from inclusive, to exclusive). */
    List<DonationClaim> findByClaimDateGreaterThanEqualAndClaimDateLessThan(java.time.LocalDateTime from,
                                                                            java.time.LocalDateTime to);
}
