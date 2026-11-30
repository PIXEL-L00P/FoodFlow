package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.DistributionRecord;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/** Database access for distribution_record rows. */
public interface DistributionRecordRepository extends JpaRepository<DistributionRecord, Long> {

    /** True if this claim's food was already reported as distributed (one record per claim). */
    boolean existsByClaim(DonationClaim claim);

    /**
     * For the impact report: one recipient's distributions inside a time range, oldest first.
     * "ClaimRecipient" follows the links record.claim.recipient (an SQL JOIN); "Between" = from <= time <= to.
     */
    List<DistributionRecord> findByClaimRecipientAndDistributionTimeBetweenOrderByDistributionTimeAsc(
            RecipientOrganization recipient, LocalDateTime from, LocalDateTime to);
}
