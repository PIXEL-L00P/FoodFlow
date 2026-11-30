package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.InspectionForm;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodInspection;
import com.foodflow.foodflow_server.model.MarkEventType;
import com.foodflow.foodflow_server.repository.DonationClaimRepository;
import com.foodflow.foodflow_server.repository.FoodInspectionRepository;
import java.time.LocalDateTime;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business rules for the food inspection.
 *
 * Rule: after the pickup, the RECIPIENT records a FoodInspection (condition of the food);
 * then the claim becomes COMPLETED, the donation becomes COMPLETED, and the system issues the
 * provider's certificate (the provider never asks for it).
 */
@Service
public class InspectionService {

    private final DonationClaimRepository claimRepository;
    private final FoodInspectionRepository inspectionRepository;
    private final DonationService donationService;
    private final CertificateService certificateService;
    private final NotificationService notificationService;
    private final NegativeMarkService negativeMarkService;

    public InspectionService(DonationClaimRepository claimRepository, FoodInspectionRepository inspectionRepository,
                             DonationService donationService, CertificateService certificateService,
                             NotificationService notificationService, NegativeMarkService negativeMarkService) {
        this.negativeMarkService = negativeMarkService;
        this.claimRepository = claimRepository;
        this.inspectionRepository = inspectionRepository;
        this.donationService = donationService;
        this.certificateService = certificateService;
        this.notificationService = notificationService;
    }

    /**
     * Saves the inspection and completes the claim, all in ONE transaction: if any step fails, nothing
     * is saved (no half-finished claim).
     *
     * Checks on the server (the claim id comes from the address):
     *  - the person is the claim's RECIPIENT (the provider cannot inspect the food for them)
     *  - the claim is COLLECTED (pickup recorded) and has no inspection yet
     */
    @Transactional
    public void recordInspection(Long recipientId, Long claimId, InspectionForm form) {
        DonationClaim claim = claimRepository.findById(claimId)
                .filter(c -> c.getRecipient().getUserId().equals(recipientId))
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        if (claim.getStatus() != ClaimStatus.COLLECTED) {
            throw new BusinessRuleException("The food can be inspected only after the pickup is recorded.");
        }
        if (inspectionRepository.existsByClaim(claim)) {
            throw new BusinessRuleException("This claim has already been inspected.");
        }
        if (isInspectionLate(claim)) {
            // After the deadline the 5-minute job completes the claim by itself, so a late inspection would
            // race with it. Refuse with a clear reason instead.
            throw new BusinessRuleException("The " + INSPECTION_WINDOW_HOURS + "-hour time for the food inspection "
                    + "is over. The system completes the claim by itself.");
        }
        String notes = (form.getNotes() == null || form.getNotes().isBlank()) ? null : form.getNotes().trim();
        inspectionRepository.save(new FoodInspection(claim, form.getFoodCondition(), notes));

        finish(claim);

        String food = claim.getDonation().getFoodName();
        notificationService.notify(claim.getRecipient(), "Your claim for \"" + food + "\" is completed. Thank you!");
        notificationService.notify(claim.getDonation().getProvider(),
                "The donation \"" + food + "\" was collected and completed. Thank you for donating!");
    }

    // ===================== The 24-hour inspection deadline (business rule "Food inspection deadline") =====================
    //
    // After COLLECTED the recipient must record the food inspection within 24 HOURS. If they do not, the
    // system completes the claim by itself (claim + donation COMPLETED, certificate issued) and counts a
    // MISSED INSPECTION for the recipient.

    /** The recipient's time for the inspection, counted from the moment the pickup was first confirmed. */
    public static final int INSPECTION_WINDOW_HOURS = 24;

    /** When the inspection must be done by (null if the pickup time was not saved, which should not happen). */
    public static LocalDateTime inspectionDeadline(DonationClaim claim) {
        return claim.getCollectionTime() == null ? null : claim.getCollectionTime().plusHours(INSPECTION_WINDOW_HOURS);
    }

    private static boolean isInspectionLate(DonationClaim claim) {
        LocalDateTime deadline = inspectionDeadline(claim);
        return deadline != null && LocalDateTime.now().isAfter(deadline);
    }

    /** COLLECTED claims whose 24-hour inspection time is over (the 5-minute job completes them). */
    @Transactional(readOnly = true)
    public List<Long> findOverdueInspectionIds() {
        return claimRepository.findByStatus(ClaimStatus.COLLECTED).stream()
                .filter(InspectionService::isInspectionLate)
                .map(DonationClaim::getClaimId)
                .toList();
    }

    /**
     * The recipient missed the inspection deadline: the SYSTEM completes the claim. There is no FoodInspection
     * row (nobody inspected anything); the claim's reason says what happened, and the recipient is told it counts
     * as a missed inspection. Re-checked first, because the recipient may have inspected a second ago.
     */
    @Transactional
    public void completeWithoutInspection(Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId).orElse(null);
        if (claim == null || claim.getStatus() != ClaimStatus.COLLECTED || !isInspectionLate(claim)
                || inspectionRepository.existsByClaim(claim)) {
            return; // inspected or changed in the meantime: nothing to do
        }
        claim.setStatusReason("Completed by the system: the food inspection was not recorded within "
                + INSPECTION_WINDOW_HOURS + " hours");
        finish(claim);

        // A MISSED INSPECTION counts for the RECIPIENT. NegativeMarkService decides if it is still free or costs -1
        // (limits in PlatformRules) and tells the recipient itself.
        negativeMarkService.record(claim.getRecipient(), MarkEventType.MISSED_INSPECTION, claim);
        String food = claim.getDonation().getFoodName();
        notificationService.notify(claim.getRecipient(), "You did not record the food inspection for \"" + food
                + "\" within " + INSPECTION_WINDOW_HOURS + " hours, so the system completed the claim.");
        notificationService.notify(claim.getDonation().getProvider(),
                "The donation \"" + food + "\" was collected and completed. Thank you for donating!");
    }

    /**
     * The SAME finishing steps for both ways a claim ends (inspection recorded, or deadline missed):
     * claim COMPLETED, receipt time, donation COMPLETED, then the certificate. The order matters: the claim must
     * be COMPLETED before certificateService.issueFor (it refuses any other status).
     */
    private void finish(DonationClaim claim) {
        claim.setStatus(ClaimStatus.COMPLETED);
        claim.setReceiptTime(LocalDateTime.now());
        claimRepository.save(claim);
        donationService.markCompleted(claim.getDonation());
        certificateService.issueFor(claim); // the system issues the provider's certificate
    }
}
