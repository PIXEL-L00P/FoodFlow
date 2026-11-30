package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ProofReviewRow;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.DistributionProof;
import com.foodflow.foodflow_server.model.DistributionRecord;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.MarkEventType;
import com.foodflow.foodflow_server.model.ProofStatus;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.DistributionProofRepository;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * An administrator checks a recipient's distribution proof photo.
 *
 * Rules:
 *  - VERIFIED proof raises the RECIPIENT's reputationScore.
 *  - REJECTED proof records a negative mark on the recipient, and a written reason is REQUIRED.
 *  - It affects ONLY the recipient. The provider's certificate is never touched.
 *  - Who decided and when is recorded on the proof (verifiedByAdmin, verifiedAt).
 * Both OWNER and ADMIN may do this (the URL starts with /admin/, which AccessInterceptor guards).
 */
@Service
public class ProofVerificationService {

    /** How many points one verified proof adds to the reputation score. One named place to change it. */
    public static final int REPUTATION_GAIN = 1;

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##");

    private final DistributionProofRepository proofRepository;
    private final AdministratorRepository administratorRepository;
    private final NotificationService notificationService;
    private final NegativeMarkService negativeMarkService;

    public ProofVerificationService(DistributionProofRepository proofRepository,
                                    AdministratorRepository administratorRepository,
                                    NotificationService notificationService, NegativeMarkService negativeMarkService) {
        this.negativeMarkService = negativeMarkService;
        this.proofRepository = proofRepository;
        this.administratorRepository = administratorRepository;
        this.notificationService = notificationService;
    }

    /** Proofs waiting for a decision, oldest first (the longest waiting is at the top). */
    @Transactional(readOnly = true)
    public List<ProofReviewRow> listPending() {
        return proofRepository.findByStatusOrderByUploadedAtAsc(ProofStatus.PENDING).stream()
                .map(this::toRow)
                .toList();
    }

    /** Where the photo of a proof is (for the page to show it). */
    @Transactional(readOnly = true)
    public StoredDocument findPhoto(Long proofId) {
        DistributionProof proof = proofRepository.findById(proofId)
                .orElseThrow(() -> new BusinessRuleException("This proof was not found."));
        return new StoredDocument(proof.getFilePath(), proof.getOriginalName());
    }

    /** The photo is good: VERIFIED, and the recipient's reputation goes up. */
    @Transactional
    public void verify(Long adminId, Long proofId) {
        DistributionProof proof = findPending(proofId);
        RecipientOrganization recipient = recipientOf(proof);
        recipient.setReputationScore(recipient.getReputationScore() + REPUTATION_GAIN);
        decide(proof, adminId, ProofStatus.VERIFIED, null);
        notificationService.notify(recipient, "Your distribution proof for \"" + foodNameOf(proof)
                + "\" was verified. Thank you!");
    }

    /** The photo is not accepted: REJECTED with a REQUIRED reason, and the recipient gets a negative mark. */
    @Transactional
    public void reject(Long adminId, Long proofId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Please write a reason for rejecting the proof.");
        }
        String cleanReason = reason.trim();
        if (cleanReason.length() > 500) { // same as the status_reason column
            throw new BusinessRuleException("The reason must be at most 500 characters.");
        }
        DistributionProof proof = findPending(proofId);
        RecipientOrganization recipient = recipientOf(proof);
        decide(proof, adminId, ProofStatus.REJECTED, cleanReason);
        // A failed proof costs the RECIPIENT a mark. NegativeMarkService owns the counting (and the 30-day rules
        // in PlatformRules), so this code no longer adds to negativeMarkCount by hand.
        negativeMarkService.record(recipient, MarkEventType.FAILED_PROOF, proof.getRecord().getClaim());
        notificationService.notify(recipient, "Your distribution proof for \"" + foodNameOf(proof)
                + "\" was rejected. Reason: " + cleanReason);
    }

    // The recipient and proof are "managed" objects inside this @Transactional method: changing them
    // (score, status) is saved automatically when the method ends, no extra save() call needed.

    private void decide(DistributionProof proof, Long adminId, ProofStatus status, String reason) {
        Administrator admin = administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Only administrators can verify proofs."));
        proof.setStatus(status);
        proof.setStatusReason(reason);
        proof.setVerifiedByAdmin(admin);
        proof.setVerifiedAt(LocalDateTime.now());
    }

    /** Loads a proof for a decision; refuses one that is already decided (double click, old page, two admins). */
    private DistributionProof findPending(Long proofId) {
        DistributionProof proof = proofRepository.findById(proofId)
                .orElseThrow(() -> new BusinessRuleException("This proof was not found."));
        if (proof.getStatus() != ProofStatus.PENDING) {
            throw new BusinessRuleException("This proof has already been checked.");
        }
        return proof;
    }

    private static RecipientOrganization recipientOf(DistributionProof proof) {
        return proof.getRecord().getClaim().getRecipient();
    }

    private static String foodNameOf(DistributionProof proof) {
        return proof.getRecord().getClaim().getDonation().getFoodName();
    }

    private ProofReviewRow toRow(DistributionProof p) {
        DistributionRecord r = p.getRecord();
        FoodDonation d = r.getClaim().getDonation();
        RecipientOrganization recipient = r.getClaim().getRecipient();
        String unit = d.getQuantityUnit().getLabel();
        return new ProofReviewRow(p.getProofId(), d.getFoodName(),
                QUANTITY.format(d.getQuantity()) + " " + unit,
                recipient.getOrganizationName(), recipient.getReputationScore(), recipient.getNegativeMarkCount(),
                r.getDistributionTime().format(DAY_TIME), r.getPeopleServed(),
                QUANTITY.format(r.getQuantityDistributed()) + " " + unit,
                (r.getNotes() == null || r.getNotes().isBlank()) ? null : r.getNotes(),
                p.getUploadedAt().format(DAY_TIME));
    }
}
