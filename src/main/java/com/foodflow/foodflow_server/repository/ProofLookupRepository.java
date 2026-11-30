package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.DistributionProof;
import com.foodflow.foodflow_server.model.ProofStatus;
import org.springframework.data.repository.Repository;

/**
 * READ-ONLY look-ups of distribution proofs for (the public profile).
 * Same idea as ClaimLookupRepository: DistributionProof belongs to distribution, so other code never adds
 * methods to its repository. Extending the small "Repository" gives no save or delete methods at all.
 */
public interface ProofLookupRepository extends Repository<DistributionProof, Long> {

    /** How many of this recipient's proofs have this status. Follows proof -> record -> claim -> recipient. */
    long countByRecord_Claim_Recipient_UserIdAndStatus(Long recipientId, ProofStatus status);
}
