package com.foodflow.foodflow_server.repository;

import com.foodflow.foodflow_server.model.Dispute;
import com.foodflow.foodflow_server.model.DisputeStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/** Database access for disputes. */
public interface DisputeRepository extends JpaRepository<Dispute, Long> {

    /** "My disputes": the ones I reported OR the ones about me, newest first. */
    @Query("select d from Dispute d where d.reportedBy.userId = :userId or d.otherParty.userId = :userId "
            + "order by d.createdAt desc")
    List<Dispute> findForUser(@Param("userId") Long userId);

    /** Admin list: e.g. all OPEN ones, oldest first (the one waiting longest on top). */
    List<Dispute> findByStatusOrderByCreatedAtAsc(DisputeStatus status);

    List<Dispute> findTop30ByStatusOrderByResolvedAtDesc(DisputeStatus status);

    /** Only one OPEN dispute per claim at a time. */
    boolean existsByClaimAndStatus(DonationClaim claim, DisputeStatus status);

    long countByStatus(DisputeStatus status);

    /** System reports: disputes opened / resolved in a date range (from inclusive, to exclusive). */
    long countByCreatedAtGreaterThanEqualAndCreatedAtLessThan(java.time.LocalDateTime from, java.time.LocalDateTime to);

    long countByResolvedAtGreaterThanEqualAndResolvedAtLessThan(java.time.LocalDateTime from, java.time.LocalDateTime to);
}
