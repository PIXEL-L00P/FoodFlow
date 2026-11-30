package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.DistributionProof;
import com.foodflow.foodflow_server.model.DistributionRecord;
import java.util.Optional;
import com.foodflow.foodflow_server.model.ProofStatus;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * Database access for distribution_proof rows.
 * A name can follow links: "RecordClaimRecipient" means proof.record.claim.recipient (SQL JOINs).
 */
public interface DistributionProofRepository extends JpaRepository<DistributionProof, Long> {

    /** "My distribution" page: one recipient's proofs (each with its record), newest first. */
    List<DistributionProof> findByRecordClaimRecipientOrderByUploadedAtDesc(RecipientOrganization recipient);

    /** The proof of one distribution record (for the impact report's "photo check" column). */
    Optional<DistributionProof> findByRecord(DistributionRecord record);

    /** For the admin proof page (part 10): proofs with this status, oldest first. */
    List<DistributionProof> findByStatusOrderByUploadedAtAsc(ProofStatus status);
}
