package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.DistributionForm;
import com.foodflow.foodflow_server.dto.DistributionRow;
import com.foodflow.foodflow_server.dto.ReadyClaimRow;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DistributionProof;
import com.foodflow.foodflow_server.model.DistributionRecord;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.repository.DistributionProofRepository;
import com.foodflow.foodflow_server.repository.DistributionRecordRepository;
import com.foodflow.foodflow_server.repository.DonationClaimRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import java.io.IOException;
import java.text.DecimalFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/**
 * Business rules for the distribution record and its proof photo.
 *
 * Rule: after collecting, the RECIPIENT distributes the food and uploads a proof photo.
 * We ask for it once the claim is COMPLETED (food received and inspected). One record + one photo per
 * claim. The photo starts PENDING; an administrator verifies it in part 10, which changes only the
 * recipient's reputation, never the provider's certificate.
 */
@Service
public class DistributionService {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##");

    private final DonationClaimRepository claimRepository;
    private final DistributionRecordRepository recordRepository;
    private final DistributionProofRepository proofRepository;
    private final UserRepository userRepository;
    private final ProofStorageService proofStorage;

    public DistributionService(DonationClaimRepository claimRepository, DistributionRecordRepository recordRepository,
                               DistributionProofRepository proofRepository, UserRepository userRepository,
                               ProofStorageService proofStorage) {
        this.claimRepository = claimRepository;
        this.recordRepository = recordRepository;
        this.proofRepository = proofRepository;
        this.userRepository = userRepository;
        this.proofStorage = proofStorage;
    }

    /** "To do": this recipient's COMPLETED claims that have no distribution record yet. */
    @Transactional(readOnly = true)
    public List<ReadyClaimRow> listReady(Long recipientId) {
        RecipientOrganization recipient = findRecipient(recipientId);
        return claimRepository.findByRecipientOrderByClaimDateDesc(recipient).stream()
                .filter(c -> c.getStatus() == ClaimStatus.COMPLETED)
                .filter(c -> !recordRepository.existsByClaim(c))
                .map(c -> new ReadyClaimRow(c.getClaimId(), c.getDonation().getFoodName(),
                        QUANTITY.format(c.getDonation().getQuantity()) + " " + c.getDonation().getQuantityUnit().getLabel(),
                        c.getDonation().getProvider().getBusinessName(),
                        c.getReceiptTime() == null ? "" : c.getReceiptTime().format(DAY_TIME)))
                .toList();
    }

    /** "Done": this recipient's recorded distributions with the state of their proof photo. */
    @Transactional(readOnly = true)
    public List<DistributionRow> listRecorded(Long recipientId) {
        RecipientOrganization recipient = findRecipient(recipientId);
        return proofRepository.findByRecordClaimRecipientOrderByUploadedAtDesc(recipient).stream()
                .map(p -> {
                    DistributionRecord r = p.getRecord();
                    FoodDonation d = r.getClaim().getDonation();
                    String label;
                    String badge;
                    switch (p.getStatus()) {
                        case PENDING -> { label = "Waiting for the administrator"; badge = "badge-warning"; }
                        case VERIFIED -> { label = "Verified"; badge = "badge-success"; }
                        default -> { label = "Rejected"; badge = "badge-danger"; }
                    }
                    return new DistributionRow(r.getClaim().getClaimId(), d.getFoodName(),
                            r.getDistributionTime().format(DAY_TIME), r.getPeopleServed(),
                            QUANTITY.format(r.getQuantityDistributed()) + " " + d.getQuantityUnit().getLabel(),
                            label, badge, p.getStatusReason());
                })
                .toList();
    }

    /**
     * Checks the form and the photo. Returns field name -> message (empty map = all fine), so the
     * messages appear next to the inputs. The photo's message uses the field name "proof".
     */
    @Transactional(readOnly = true)
    public Map<String, String> findProblems(Long recipientId, Long claimId, DistributionForm form, MultipartFile photo) {
        Map<String, String> problems = new LinkedHashMap<>();
        DonationClaim claim = claimRepository.findById(claimId).orElse(null);
        if (claim == null) {
            return problems; // record() reports "not found"
        }
        LocalDateTime time = form.getDistributionTime();
        if (time == null) {
            problems.put("distributionTime", "Please choose when the food was given out");
        } else if (time.isAfter(LocalDateTime.now())) {
            problems.put("distributionTime", "The time cannot be in the future");
        } else if (claim.getPickupSchedule() != null && time.isBefore(claim.getPickupSchedule())) {
            // Why the pickup time and not collectionTime: collectionTime is the moment someone pressed
            // "Confirm pickup", which can be hours or a day after the real handover. The food cannot be
            // collected before the scheduled pickup time (the confirm button opens then), so that is the
            // earliest it could have been given out.
            problems.put("distributionTime", "The food cannot be given out before the pickup time");
        }
        if (form.getPeopleServed() == null || form.getPeopleServed() < 1) {
            problems.put("peopleServed", "Please enter how many people received food (at least 1)");
        } else if (form.getPeopleServed() > 1_000_000) {
            problems.put("peopleServed", "That number is too large");
        }
        Double quantity = form.getQuantityDistributed();
        double donated = claim.getDonation().getQuantity();
        if (quantity == null || quantity <= 0) {
            problems.put("quantityDistributed", "Please enter how much was given out");
        } else if (quantity > donated) {
            problems.put("quantityDistributed", "You cannot give out more than was donated ("
                    + QUANTITY.format(donated) + " " + claim.getDonation().getQuantityUnit().getLabel() + ")");
        }
        if (form.getNotes() != null && form.getNotes().trim().length() > 500) {
            problems.put("notes", "The note must be at most 500 characters");
        }
        String photoProblem = proofStorage.findProblem(photo);
        if (photoProblem != null) {
            problems.put("proof", photoProblem);
        }
        return problems;
    }

    /**
     * Saves the distribution record and its proof photo (status PENDING).
     * Checks on the server (the claim id comes from the address): the claim is THIS recipient's, it is
     * COMPLETED, and it has no record yet. The form rules are checked again here.
     */
    @Transactional
    public void record(Long recipientId, Long claimId, DistributionForm form, MultipartFile photo) {
        DonationClaim claim = claimRepository.findById(claimId)
                .filter(c -> c.getRecipient().getUserId().equals(recipientId))
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        if (claim.getStatus() != ClaimStatus.COMPLETED) {
            throw new BusinessRuleException("You can report the distribution after the food inspection is done.");
        }
        if (recordRepository.existsByClaim(claim)) {
            throw new BusinessRuleException("The distribution of this claim was already reported.");
        }
        Map<String, String> problems = findProblems(recipientId, claimId, form, photo);
        if (!problems.isEmpty()) {
            throw new BusinessRuleException(problems.values().iterator().next());
        }

        StoredDocument stored;
        try {
            stored = proofStorage.store(photo);
        } catch (IOException e) {
            throw new BusinessRuleException("The photo could not be saved. Please try again.");
        }
        try {
            String notes = (form.getNotes() == null || form.getNotes().isBlank()) ? null : form.getNotes().trim();
            DistributionRecord record = recordRepository.save(new DistributionRecord(claim,
                    form.getDistributionTime(), form.getPeopleServed(), form.getQuantityDistributed(), notes));
            proofRepository.save(new DistributionProof(record, stored.path(), stored.originalName()));
        } catch (RuntimeException e) {
            proofStorage.delete(stored); // do not leave an orphan photo when the database save fails
            throw e;
        }
    }

    private RecipientOrganization findRecipient(Long recipientId) {
        return userRepository.findById(recipientId)
                .filter(RecipientOrganization.class::isInstance)
                .map(RecipientOrganization.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Only recipient organizations report distributions."));
    }
}
