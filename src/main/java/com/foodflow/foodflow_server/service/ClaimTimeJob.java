package com.foodflow.foodflow_server.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * The claim clock. Every 5 minutes it applies the time rules to claims.
 * Now: a PENDING claim the provider did not answer within 1 hour of the claim (or before its pickup time,
 * whichever comes first) -> CANCELLED, both sides notified, the recipient gets no mark, the food goes back
 * on the list. Also the 24-hour pickup confirmation rules (MISSED "Pickup not confirmed", missed
 * confirmation) and the 24-hour inspection deadline (the system completes the claim by itself).
 *
 * HOW IT RUNS: @Scheduled tells Spring "call this method on a timer". It works because the main
 * application class has @EnableScheduling.
 *
 * fixedDelay = wait 5 minutes AFTER the previous run finished (so runs never overlap).
 * initialDelay = wait 1 minute after the server starts before the first run.
 *
 * The rules themselves live in ClaimService; this class only decides WHEN to run them and keeps
 * one bad claim from stopping the others (each claim is handled in its own try/catch).
 */
@Component
public class ClaimTimeJob {

    private static final Logger log = LoggerFactory.getLogger(ClaimTimeJob.class);

    private final ClaimService claimService;
    private final InspectionService inspectionService;

    public ClaimTimeJob(ClaimService claimService, InspectionService inspectionService) {
        this.claimService = claimService;
        this.inspectionService = inspectionService;
    }

    @Scheduled(fixedDelay = 5 * 60 * 1000, initialDelay = 60 * 1000)
    public void run() {
        runOnce();
    }

    /** One pass of the rules. Public so it can also be called directly (for example from a test). */
    public void runOnce() {
        for (Long id : claimService.findUnansweredClaimIds()) {
            try {
                claimService.cancelUnanswered(id);
                log.info("Claim {} closed: the provider did not respond in time", id);
            } catch (RuntimeException e) {
                log.error("Could not close unanswered claim {}", id, e); // keep going with the others
            }
        }
        // Approved, and NEITHER side confirmed the pickup within 24 hours -> MISSED ("Pickup not confirmed").
        for (Long id : claimService.findUnconfirmedClaimIds()) {
            try {
                claimService.markPickupNotConfirmed(id);
                log.info("Claim {} marked: pickup not confirmed by either side", id);
            } catch (RuntimeException e) {
                log.error("Could not mark claim {} as pickup not confirmed", id, e);
            }
        }
        // Picked up, but only ONE side confirmed within 24 hours -> the other side had a missed confirmation.
        for (Long id : claimService.findClaimsToCheckConfirmationIds()) {
            try {
                claimService.checkConfirmation(id);
            } catch (RuntimeException e) {
                log.error("Could not check the pickup confirmation of claim {}", id, e);
            }
        }
        // Collected, but the recipient did not record the food inspection within 24 hours ->
        // the system completes the claim (certificate included) and counts a missed inspection.
        for (Long id : inspectionService.findOverdueInspectionIds()) {
            try {
                inspectionService.completeWithoutInspection(id);
                log.info("Claim {} completed by the system: the inspection deadline passed", id);
            } catch (RuntimeException e) {
                log.error("Could not complete claim {} after the inspection deadline", id, e);
            }
        }
    }
}
