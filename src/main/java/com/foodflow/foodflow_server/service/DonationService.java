package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.DonationForm;
import com.foodflow.foodflow_server.dto.DonationRow;
import com.foodflow.foodflow_server.dto.FlaggedDonationView;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.DonationClaimRepository;
import com.foodflow.foodflow_server.repository.FoodDonationRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.DecimalFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Business rules for food donations.
 *
 * A provider POSTS a donation, UPDATES or CANCELS it, and sees the HISTORY.
 * The SYSTEM decides the status from the time left before expiry (business rule "Donation eligibility"),
 * with the limits from EligibilityRuleService. The same decision is used again when food goes
 * "back on the list" after a cancelled claim, so there is only ONE eligibility check in the code.
 *
 * Other code changes a donation's status ONLY through the status methods
 * (markClaimed, markCompleted, returnToList), never with donation.setStatus(...) directly.
 */
@Service
public class DonationService {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##");

    /** A claim in one of these statuses means a recipient is on its way: the provider can't edit or cancel here. */
    private static final Set<ClaimStatus> ACTIVE_CLAIMS = Set.of(ClaimStatus.PENDING, ClaimStatus.APPROVED);

    private final FoodDonationRepository donationRepository;
    private final EligibilityRuleService eligibilityRules;
    private final NotificationService notificationService;
    private final UserRepository userRepository;
    private final DonationClaimRepository claimRepository;
    private final AdministratorRepository administratorRepository;

    public DonationService(FoodDonationRepository donationRepository, EligibilityRuleService eligibilityRules,
                           NotificationService notificationService, UserRepository userRepository,
                           DonationClaimRepository claimRepository, AdministratorRepository administratorRepository) {
        this.donationRepository = donationRepository;
        this.eligibilityRules = eligibilityRules;
        this.notificationService = notificationService;
        this.userRepository = userRepository;
        this.claimRepository = claimRepository;
        this.administratorRepository = administratorRepository;
    }

    // ===================== the provider's own donations =====================

    /**
     * The rules that compare times. Returns field -> message (empty = all fine), so the controller can
     * show each message NEXT TO its box (same idea as AccountVerificationService for registration).
     * Only called when every time box is filled in (the @NotNull messages come first).
     */
    public Map<String, String> findTimeProblems(DonationForm form, LocalDateTime now) {
        Map<String, String> problems = new LinkedHashMap<>();
        LocalDateTime expiry = form.getExpiryTime();
        if (!expiry.isAfter(now)) {
            problems.put("expiryTime", "The expiry time must be in the future");
        }
        if (form.getPreparationTime() != null) {
            if (form.getPreparationTime().isAfter(now)) {
                problems.put("preparationTime", "The preparation time can't be in the future");
            } else if (!form.getPreparationTime().isBefore(expiry)) {
                problems.put("preparationTime", "The food must be prepared before it expires");
            }
        }
        if (!form.getPickupStartTime().isBefore(form.getPickupDeadline())) {
            problems.put("pickupDeadline", "The pickup deadline must be after the pickup start");
        } else if (form.getPickupDeadline().isAfter(expiry)) {
            problems.put("pickupDeadline", "The pickup window must end before the expiry time");
        } else if (!form.getPickupDeadline().isAfter(now)) {
            problems.put("pickupDeadline", "The pickup deadline must be in the future");
        }
        return problems;
    }

    /**
     * Post donation: saves the donation and lets the SYSTEM decide its status.
     * NOT_ELIGIBLE is saved too (as a record) with the reason, and the provider is told why; it can't be
     * edited afterwards ("no looping back to edit"). The controller has already checked the form.
     * @return the decided status, so the page can show the matching message
     */
    @Transactional
    public DonationStatus create(Long providerId, DonationForm form) {
        FoodProvider provider = findProvider(providerId);
        FoodDonation donation = new FoodDonation(provider, form.getFoodName().trim(), form.getFoodType(),
                form.getQuantity(), form.getQuantityUnit(), form.getPreparationTime(), form.getExpiryTime(),
                blankToNull(form.getPackagingDetails()), blankToNull(form.getHandlingDetails()),
                form.getArea().trim(), form.getPickupLocation().trim(),
                form.getPickupStartTime(), form.getPickupDeadline());
        decideEligibility(donation, LocalDateTime.now(), "when it was posted");
        donationRepository.save(donation);
        notifyProviderOfDecision(donation);
        return donation.getStatus();
    }

    /**
     * Edit a donation. Allowed only while nobody has claimed it (AVAILABLE or NEEDS_REVIEW, no active claim),
     * because a recipient decided based on what was posted. The eligibility is decided AGAIN from the new times.
     */
    @Transactional
    public DonationStatus update(Long providerId, Long donationId, DonationForm form) {
        FoodDonation d = findOwn(providerId, donationId);
        requireChangeable(d, "changed");
        d.setFoodName(form.getFoodName().trim());
        d.setFoodType(form.getFoodType());
        d.setQuantity(form.getQuantity());
        d.setQuantityUnit(form.getQuantityUnit());
        d.setPreparationTime(form.getPreparationTime());
        d.setExpiryTime(form.getExpiryTime());
        d.setPackagingDetails(blankToNull(form.getPackagingDetails()));
        d.setHandlingDetails(blankToNull(form.getHandlingDetails()));
        d.setArea(form.getArea().trim());
        d.setPickupLocation(form.getPickupLocation().trim());
        d.setPickupStartTime(form.getPickupStartTime());
        d.setPickupDeadline(form.getPickupDeadline());
        decideEligibility(d, LocalDateTime.now(), "after your change");
        notifyProviderOfDecision(d);
        return d.getStatus(); // no save(): Hibernate writes the changes when the transaction ends
    }

    /** The provider takes the donation back (CANCELLED). The reason is optional and kept as a record. */
    @Transactional
    public void cancel(Long providerId, Long donationId, String reason) {
        FoodDonation d = findOwn(providerId, donationId);
        requireChangeable(d, "cancelled");
        String note = blankToNull(reason);
        if (note != null && note.length() > 300) {
            throw new BusinessRuleException("Please keep the reason under 300 characters");
        }
        d.setStatus(DonationStatus.CANCELLED);
        d.setStatusReason(note == null ? "Cancelled by the provider" : "Cancelled by the provider: " + note);
    }

    /** The form for "Edit donation", filled with the saved values. */
    @Transactional(readOnly = true)
    public DonationForm formFor(Long providerId, Long donationId) {
        FoodDonation d = findOwn(providerId, donationId);
        requireChangeable(d, "changed");
        DonationForm f = new DonationForm();
        f.setFoodName(d.getFoodName());
        f.setFoodType(d.getFoodType());
        f.setQuantity(d.getQuantity());
        f.setQuantityUnit(d.getQuantityUnit());
        f.setPreparationTime(d.getPreparationTime());
        f.setExpiryTime(d.getExpiryTime());
        f.setPackagingDetails(d.getPackagingDetails());
        f.setHandlingDetails(d.getHandlingDetails());
        f.setArea(d.getArea());
        f.setPickupLocation(d.getPickupLocation());
        f.setPickupStartTime(d.getPickupStartTime());
        f.setPickupDeadline(d.getPickupDeadline());
        return f;
    }

    /** Donation history: all of this provider's donations, newest first. */
    @Transactional(readOnly = true)
    public List<DonationRow> history(Long providerId) {
        FoodProvider provider = findProvider(providerId);
        return donationRepository.findByProviderOrderByCreatedAtDesc(provider).stream().map(this::toRow).toList();
    }

    // ===================== admin review of FLAGGED donations =====================

    /** All NEEDS_REVIEW donations, oldest first (the one waiting longest is at the top). */
    @Transactional(readOnly = true)
    public List<FlaggedDonationView> listFlagged() {
        LocalDateTime now = LocalDateTime.now();
        long minimum = eligibilityRules.getMinimumHours();
        return donationRepository.findByStatusOrderByCreatedAtAsc(DonationStatus.NEEDS_REVIEW).stream()
                .map(d -> toFlaggedView(d, now, minimum)).toList();
    }

    @Transactional(readOnly = true)
    public long countFlagged() {
        return donationRepository.countByStatus(DonationStatus.NEEDS_REVIEW);
    }

    /**
     * reviewFlaggedDonation: an administrator with admin access
     * approves (-> AVAILABLE, recipients can claim it) or rejects (-> NOT_ELIGIBLE, reason REQUIRED) a
     * NEEDS_REVIEW donation. Who and when is recorded; the provider is notified either way.
     *
     * Approve is refused when less than the minimum time is left NOW (time passes while it waits):
     * recipients only see donations with more than that, so "available" would help nobody.
     */
    @Transactional
    public void reviewFlagged(Long adminId, Long donationId, AdminAccountService.Decision decision, String reason) {
        if (decision == null) {
            throw new BusinessRuleException("Please choose Approve or Reject");
        }
        String cleanReason = blankToNull(reason);
        if (decision == AdminAccountService.Decision.REJECT && cleanReason == null) {
            throw new BusinessRuleException("Please write the reason for rejecting this donation");
        }
        if (cleanReason != null && cleanReason.length() > 400) {
            throw new BusinessRuleException("Please keep the reason under 400 characters");
        }
        FoodDonation d = donationRepository.findById(donationId)
                .orElseThrow(() -> new BusinessRuleException("Donation not found"));
        if (d.getStatus() != DonationStatus.NEEDS_REVIEW) {
            // e.g. another admin decided a moment ago, it expired, or the provider cancelled it
            throw new BusinessRuleException("This donation is no longer waiting for review (it is now "
                    + d.getStatus().getLabel().toLowerCase(Locale.ROOT) + ")");
        }
        Administrator admin = administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));
        LocalDateTime now = LocalDateTime.now();

        if (decision == AdminAccountService.Decision.APPROVE) {
            long minimum = eligibilityRules.getMinimumHours();
            if (!d.getExpiryTime().isAfter(now.plusHours(minimum))) {
                throw new BusinessRuleException("Less than " + minimum + " hours are left now, so recipients "
                        + "couldn't collect it in time. Please reject it instead.");
            }
            d.setStatus(DonationStatus.AVAILABLE);
            d.setStatusReason(cleanReason == null ? "Checked and approved by an administrator"
                    : "Approved by an administrator: " + cleanReason);
            notificationService.notify(d.getProvider(), "Good news: an administrator checked your donation \""
                    + d.getFoodName() + "\". It is available now and recipients can claim it.");
        } else {
            d.setStatus(DonationStatus.NOT_ELIGIBLE);
            d.setStatusReason("Rejected by an administrator: " + cleanReason);
            notificationService.notify(d.getProvider(), "Your donation \"" + d.getFoodName()
                    + "\" was not approved. Reason: " + cleanReason);
        }
        d.markReviewed(admin, now); // who + when (no save(): written when the transaction ends)
    }

    // ===================== expiry (DonationExpiryJob, every 5 minutes) =====================

    /**
     * Business rule "Expiry": unclaimed donations (AVAILABLE / NEEDS_REVIEW) whose expiry time has passed
     * become EXPIRED, and the provider is told. CLAIMED donations are left alone: after a claim is approved
     * the claim rules decide what happens, never this job.
     * @return how many donations expired (for the log)
     */
    @Transactional
    public int expireOverdue() {
        LocalDateTime now = LocalDateTime.now();
        List<FoodDonation> overdue = donationRepository.findByStatusInAndExpiryTimeBefore(
                List.of(DonationStatus.AVAILABLE, DonationStatus.NEEDS_REVIEW), now);
        for (FoodDonation d : overdue) {
            d.setStatus(DonationStatus.EXPIRED);
            d.setStatusReason("Expired before anyone claimed it");
            notificationService.notify(d.getProvider(), "Your donation \"" + d.getFoodName()
                    + "\" expired before anyone claimed it. Thank you for sharing; try posting earlier next time.");
        }
        return overdue.size();
    }

    // ===================== status methods =====================

    /** A provider approved a claim on this donation: it is no longer available to others. */
    @Transactional
    public void markClaimed(FoodDonation donation) {
        donation.setStatus(DonationStatus.CLAIMED);
        donation.setStatusReason(null);
        donationRepository.save(donation);
    }

    /** The claim was completed (picked up + inspected). */
    @Transactional
    public void markCompleted(FoodDonation donation) {
        donation.setStatus(DonationStatus.COMPLETED);
        donation.setStatusReason(null);
        donationRepository.save(donation);
    }

    /**
     * BACK ON THE LIST (business rule "Back on the list"): a claim was cancelled (the recipient cancelled,
     * or the provider did not answer in time), so the food may be offered again. Time has passed, so the
     * eligibility is decided AGAIN (the same check as when posting).
     *
     * SAFETY: it only acts on a donation that is still in the claim flow (AVAILABLE or CLAIMED). A donation
     * the provider CANCELLED, or one that is COMPLETED / EXPIRED, is never brought back by accident.
     * (While a claim is only PENDING the donation stays AVAILABLE, so "provider did not answer" also comes here.)
     *
     * @return the donation's new status, so the caller can tell the recipient what happened
     */
    @Transactional
    public DonationStatus returnToList(FoodDonation donation) {
        DonationStatus current = donation.getStatus();
        if (current != DonationStatus.AVAILABLE && current != DonationStatus.CLAIMED) {
            return current; // not in the claim flow any more: leave it exactly as it is
        }
        decideEligibility(donation, LocalDateTime.now(), "when a claim was cancelled");
        if (donation.getStatus() == DonationStatus.AVAILABLE) {
            donation.setStatusReason("Available again after a cancelled claim");
        }
        donationRepository.save(donation);
        // Tell the provider when their food does NOT simply go back to the list.
        if (donation.getStatus() != DonationStatus.AVAILABLE) {
            notifyProviderOfDecision(donation);
        }
        return donation.getStatus();
    }

    /**
     * The provider cancels a donation AFTER approving a claim on it (business rule "Claim flow": allowed, but the
     * provider gets a negative mark). The "Cancel" button on the claim page calls this.
     *
     * What this method does: only the DONATION. It must be CLAIMED (an approved claim is on it) and becomes
     * CANCELLED, with the reason kept. It is NOT put back on the list: the provider no longer has the food.
     * What the claim code does in the same transaction: set the claim to CANCELLED with the reason,
     * notify the recipient, and call negativeMarkService.record(provider, MarkEventType.CANCELLED_AFTER_APPROVAL, claim).
     *
     * @param reason REQUIRED: the recipient was already counting on the food, so they must be told why
     */
    @Transactional
    public void cancelAfterApproval(FoodDonation donation, String reason) {
        String note = blankToNull(reason);
        if (note == null) {
            throw new BusinessRuleException("Please write why you are cancelling (the recipient will see it)");
        }
        if (note.length() > 300) {
            throw new BusinessRuleException("Please keep the reason under 300 characters");
        }
        if (donation.getStatus() != DonationStatus.CLAIMED) {
            throw new BusinessRuleException("Only a donation with an approved claim can be cancelled this way (it is "
                    + donation.getStatus().getLabel().toLowerCase(Locale.ROOT) + ")");
        }
        donation.setStatus(DonationStatus.CANCELLED);
        donation.setStatusReason("Cancelled by the provider after approving a claim: " + note);
        donationRepository.save(donation);
    }

    /**
     * "Pickup not confirmed" (business rule "Pickup confirmation"): an APPROVED claim became MISSED because NEITHER
     * side confirmed the pickup within 24 hours. ClaimService.markPickupNotConfirmed
     * calls this right after it sets the claim to MISSED.
     *
     * The food is NOT put back on the list (nobody can say where it is any more). Without this call the donation
     * would stay CLAIMED forever, in the provider's history and on the admin Monitoring page. So it becomes
     * EXPIRED, with a reason that tells the truth. A real no-show is still settled in a dispute, which never
     * changes statuses, so nothing is lost.
     *
     * Only a CLAIMED donation is changed; any other status is left exactly as it is (nothing to undo by accident).
     */
    @Transactional
    public void markPickupMissed(FoodDonation donation) {
        if (donation.getStatus() != DonationStatus.CLAIMED) {
            return;
        }
        donation.setStatus(DonationStatus.EXPIRED);
        donation.setStatusReason("Claimed, but the pickup was not confirmed by either side within 24 hours");
        donationRepository.save(donation);
    }

    // ===================== the ONE eligibility check =====================

    /**
     * Sets status + reason from the hours left before expiry (limits from EligibilityRuleService):
     *   expiry already passed  -> EXPIRED
     *   less than minimum (2h) -> NOT_ELIGIBLE
     *   minimum to review (2-4h) -> NEEDS_REVIEW (an administrator checks it first)
     *   review (4h) or more    -> AVAILABLE
     * Minutes, not whole hours: 1 h 59 min must count as "less than 2 hours", not as 1 or 2.
     * @param when a few words for the reason, e.g. "when it was posted"
     */
    private void decideEligibility(FoodDonation d, LocalDateTime now, String when) {
        double hoursLeft = Duration.between(now, d.getExpiryTime()).toMinutes() / 60.0;
        long minimum = eligibilityRules.getMinimumHours();
        long review = eligibilityRules.getReviewHours();
        if (hoursLeft <= 0) {
            d.setStatus(DonationStatus.EXPIRED);
            d.setStatusReason("Already expired " + when);
        } else if (hoursLeft < minimum) {
            d.setStatus(DonationStatus.NOT_ELIGIBLE);
            d.setStatusReason("Less than " + minimum + " hours were left before expiry " + when
                    + ", so it can't be offered (not enough time to collect it safely)");
        } else if (hoursLeft < review) {
            d.setStatus(DonationStatus.NEEDS_REVIEW);
            d.setStatusReason(minimum + " to " + review + " hours were left before expiry " + when
                    + ": an administrator checks it before recipients can see it");
        } else {
            d.setStatus(DonationStatus.AVAILABLE);
            d.setStatusReason(null);
        }
    }

    private void notifyProviderOfDecision(FoodDonation d) {
        String name = "Your donation \"" + d.getFoodName() + "\"";
        String message = switch (d.getStatus()) {
            case AVAILABLE -> name + " is available. Recipients can see and claim it now.";
            case NEEDS_REVIEW -> name + " needs an administrator's check: " + d.getStatusReason() + ".";
            case NOT_ELIGIBLE -> name + " is not eligible: " + d.getStatusReason() + ".";
            case EXPIRED -> name + " has expired.";
            default -> null;
        };
        if (message != null) {
            notificationService.notify(d.getProvider(), message);
        }
    }

    // ===================== helpers =====================

    /** Edit / cancel only before anyone claimed it. After that the claim pages handle it. */
    private void requireChangeable(FoodDonation d, String action) {
        if (d.getStatus() != DonationStatus.AVAILABLE && d.getStatus() != DonationStatus.NEEDS_REVIEW) {
            throw new BusinessRuleException("This donation is " + d.getStatus().getLabel().toLowerCase(Locale.ROOT)
                    + ", so it can't be " + action + " any more");
        }
        if (claimRepository.existsByDonationAndStatusIn(d, ACTIVE_CLAIMS)) {
            throw new BusinessRuleException("A recipient has claimed this donation, so it can't be " + action
                    + " here. Please answer the claim on the \"Claims to review\" page.");
        }
    }

    private FoodDonation findOwn(Long providerId, Long donationId) {
        FoodDonation d = donationRepository.findById(donationId)
                .orElseThrow(() -> new BusinessRuleException("Donation not found"));
        if (!d.getProvider().getUserId().equals(providerId)) {
            throw new BusinessRuleException("Donation not found"); // same message: don't reveal other providers' donations
        }
        return d;
    }

    private FoodProvider findProvider(Long providerId) {
        if (userRepository.findById(providerId).orElse(null) instanceof FoodProvider provider) {
            return provider;
        }
        throw new BusinessRuleException("Only food providers can post donations");
    }

    private DonationRow toRow(FoodDonation d) {
        boolean open = d.getStatus() == DonationStatus.AVAILABLE || d.getStatus() == DonationStatus.NEEDS_REVIEW;
        boolean claimed = open && claimRepository.existsByDonationAndStatusIn(d, ACTIVE_CLAIMS);
        return new DonationRow(d.getDonationId(), d.getFoodName(), d.getFoodType().getLabel(),
                QUANTITY.format(d.getQuantity()) + " " + d.getQuantityUnit().getLabel(), d.getArea(),
                d.getPickupLocation(),
                d.getPickupStartTime().format(DAY_TIME) + " - " + d.getPickupDeadline().format(TIME),
                d.getExpiryTime().format(DAY_TIME), d.getCreatedAt().format(DAY_TIME),
                d.getStatus().name(), d.getStatus().getLabel(), d.getStatusReason(),
                open && !claimed, open && !claimed,
                claimed ? "A recipient has claimed it: see \"Claims to review\"" : null);
    }

    private FlaggedDonationView toFlaggedView(FoodDonation d, LocalDateTime now, long minimumHours) {
        long minutesLeft = Duration.between(now, d.getExpiryTime()).toMinutes();
        String timeLeft = minutesLeft <= 0 ? "Expired" : (minutesLeft / 60) + " h " + (minutesLeft % 60) + " min left";
        FoodProvider p = d.getProvider();
        return new FlaggedDonationView(d.getDonationId(), d.getFoodName(), d.getFoodType().getLabel(),
                QUANTITY.format(d.getQuantity()) + " " + d.getQuantityUnit().getLabel(), d.getArea(),
                d.getPickupLocation(),
                d.getPickupStartTime().format(DAY_TIME) + " - " + d.getPickupDeadline().format(TIME),
                d.getExpiryTime().format(DAY_TIME), timeLeft, minutesLeft <= minimumHours * 60,
                d.getPackagingDetails(), d.getHandlingDetails(),
                p.getBusinessName(), p.getProviderType().getLabel(), ActivityLabel.of(p.getLastLoginAt()),
                d.getCreatedAt().format(DAY_TIME), d.getStatusReason());
    }

    private static String blankToNull(String s) {
        return (s == null || s.isBlank()) ? null : s.trim();
    }
}
