package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ClaimForm;
import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.ClaimDetails;
import com.foodflow.foodflow_server.dto.ClaimRow;
import com.foodflow.foodflow_server.dto.ProviderClaimRow;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.DonationStatus;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.MarkEventType;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.repository.DistributionRecordRepository;
import com.foodflow.foodflow_server.repository.DonationClaimRepository;
import com.foodflow.foodflow_server.repository.FoodDonationRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.text.DecimalFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Business rules for claims. This first version: SUBMITTING a claim.
 * Approve / reject / cancel / pickup / inspection are added in the next steps.
 *
 * Rules:
 * - ONE claim at a time per donation: while a claim is PENDING (or APPROVED), nobody else can claim it.
 *   If it is rejected or cancelled, the donation is open again.
 * - A claim asks for the WHOLE donation (requestedQuantity = the donation's quantity), no partial claims.
 */
@Service
public class ClaimService {

    // Claims in these statuses "hold" the donation, so a second claim is refused.
    private static final List<ClaimStatus> HOLDING = List.of(ClaimStatus.PENDING, ClaimStatus.APPROVED);
    // Format for the page: "19 Nov, 7:00 PM". Locale.ENGLISH so it always prints "PM", "Nov".
    private static final DecimalFormat QUANTITY = new DecimalFormat("0.##"); // 40.0 -> "40"
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM, h:mm a", Locale.ENGLISH);

    // JPA's low-level door to the database: used only for the row lock in submit() (a repository method
    // would need a new query in FoodDonationRepository; this needs no change there).
    @PersistenceContext
    private EntityManager entityManager;

    private final DonationClaimRepository claimRepository;
    private final FoodDonationRepository donationRepository;
    private final UserRepository userRepository;
    private final EligibilityRuleService eligibilityRules;
    // A donation's status changes ONLY through DonationService,
    // and messages go through NotificationService.
    private final DonationService donationService;
    private final NotificationService notificationService;
    // Decides by itself if an event is free or costs -1, and tells the user.
    private final NegativeMarkService negativeMarkService;
    // Only to know whether a claim's distribution was already reported (shows/hides the button).
    private final DistributionRecordRepository distributionRecords;

    public ClaimService(DonationClaimRepository claimRepository, FoodDonationRepository donationRepository,
                        UserRepository userRepository, EligibilityRuleService eligibilityRules,
                        DonationService donationService, NotificationService notificationService,
                        DistributionRecordRepository distributionRecords, NegativeMarkService negativeMarkService) {
        this.distributionRecords = distributionRecords;
        this.negativeMarkService = negativeMarkService;
        this.claimRepository = claimRepository;
        this.donationRepository = donationRepository;
        this.userRepository = userRepository;
        this.eligibilityRules = eligibilityRules;
        this.donationService = donationService;
        this.notificationService = notificationService;
    }

    /**
     * Why this donation cannot be claimed right now, or empty if it can. Used by the page (to hide the
     * form and explain) and again by submit() (the server never trusts that the page was fresh).
     */
    @Transactional(readOnly = true)
    public Optional<String> blockedReason(Long donationId) {
        return blockedReason(donationRepository.findById(donationId).orElse(null));
    }

    private Optional<String> blockedReason(FoodDonation donation) {
        LocalDateTime visibleIfExpiresAfter = LocalDateTime.now().plusHours(eligibilityRules.getMinimumHours());
        if (donation == null || donation.getStatus() != DonationStatus.AVAILABLE
                || !donation.getExpiryTime().isAfter(visibleIfExpiresAfter)) {
            return Optional.of("This donation is not available any more.");
        }
        if (claimRepository.existsByDonationAndStatusIn(donation, HOLDING)) {
            return Optional.of("Another organization has already requested this donation. "
                    + "If that request is rejected or cancelled, it will be open again.");
        }
        return Optional.empty();
    }

    /**
     * Checks the pickup time rules. Returns field name -> message (empty map = all fine), so the
     * messages appear next to the inputs, like the other forms.
     *  - the time must be filled in, in the future, and BEFORE the expiry time
     *  - inside the pickup window: fine
     *  - outside the window: refused
     */
    @Transactional(readOnly = true)
    public Map<String, String> findProblems(Long donationId, ClaimForm form) {
        Map<String, String> problems = new LinkedHashMap<>();
        FoodDonation donation = donationRepository.findById(donationId).orElse(null);
        if (donation == null) {
            return problems; // submit() reports "not available"
        }
        LocalDateTime time = form.getPickupTime();
        if (time == null) {
            problems.put("pickupTime", "Please choose your pickup date and time");
            return problems;
        }
        if (!time.isAfter(LocalDateTime.now())) {
            problems.put("pickupTime", "The pickup time must be in the future");
        } else if (!time.isBefore(donation.getExpiryTime())) {
            problems.put("pickupTime", "The pickup time must be before the food expires");
        } else if (isOutsideWindow(donation, time)) {
            problems.put("pickupTime", "This time is outside the provider's pickup window. "
                    + "Please choose a time inside it.");
        }
        return problems;
    }

    private static boolean isOutsideWindow(FoodDonation d, LocalDateTime time) {
        return time.isBefore(d.getPickupStartTime()) || time.isAfter(d.getPickupDeadline());
    }

    /**
     * Saves a new PENDING claim. Everything is checked AGAIN here (the page may be minutes old).
     * @return the new claim's id
     * @throws BusinessRuleException a rule is broken; the message is shown on the page
     */
    @Transactional
    public Long submit(Long recipientId, Long donationId, ClaimForm form) {
        // DATABASE LOCK (business rule "One claim at a time"). Without it, two recipients pressing "Send claim"
        // in the same second could both pass the "nobody else has claimed it" check below, and both claims
        // would be saved. PESSIMISTIC_WRITE = "SELECT ... FOR UPDATE": the database locks THIS donation's row
        // until our transaction ends (commit or rollback). The second submit WAITS at this line; when it gets
        // the row, the first claim is already saved, so its check below says "already requested".
        // The lock is on the donation row only, so claims on other donations are not slowed down.
        FoodDonation donation = entityManager.find(FoodDonation.class, donationId, LockModeType.PESSIMISTIC_WRITE);
        Optional<String> blocked = blockedReason(donation);
        if (blocked.isPresent()) {
            throw new BusinessRuleException(blocked.get());
        }
        Map<String, String> problems = findProblems(donationId, form);
        if (!problems.isEmpty()) {
            throw new BusinessRuleException(problems.values().iterator().next());
        }
        RecipientOrganization recipient = findRecipient(recipientId);


        DonationClaim claim = new DonationClaim(donation, recipient, donation.getQuantity(),
                form.getPickupTime());
        claim.setStatus(ClaimStatus.PENDING);
        return claimRepository.save(claim).getClaimId();
    }

    /**
     * "My claims": one recipient's claims, newest first, as display-ready rows.
     * @Transactional(readOnly = true) keeps the database session open, because claim.getDonation()
     * and donation.getProvider() are LAZY (open-in-view is off), so we copy into DTOs right here.
     */
    @Transactional(readOnly = true)
    public List<ClaimRow> listForRecipient(Long recipientId) {
        RecipientOrganization recipient = findRecipient(recipientId);
        return claimRepository.findByRecipientOrderByClaimDateDesc(recipient).stream()
                .map(this::toRow)
                .toList();
    }

    /**
     * The recipient withdraws a claim. Allowed only for their OWN claim, while it is PENDING (free) or
     * APPROVED (counted as a negative mark, see below). Once the pickup is confirmed (COLLECTED) it can no longer be cancelled.
     * The claim id comes from the address, so we check the owner here: otherwise anyone could
     * cancel somebody else's claim by typing another number.
     *
     * Business rule "Back on the list": after a cancellation the food may be offered again, so the donation
     * goes through DonationService.returnToList, which runs the eligibility check AGAIN (time has passed).
     */
    @Transactional
    public void cancelByRecipient(Long recipientId, Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId)
                .filter(c -> c.getRecipient().getUserId().equals(recipientId))
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        ClaimStatus before = claim.getStatus();
        if (before != ClaimStatus.PENDING && before != ClaimStatus.APPROVED) {
            throw new BusinessRuleException("This claim can no longer be cancelled.");
        }
        claim.setStatus(ClaimStatus.CANCELLED);
        claim.setStatusReason("Cancelled by your organization");
        claimRepository.save(claim);

        FoodDonation donation = claim.getDonation();
        donationService.returnToList(donation); // CLAIMED / AVAILABLE -> eligibility check again

        if (before == ClaimStatus.APPROVED) {
            // Cancelling an APPROVED claim is COUNTED; a PENDING one is free (no call). NegativeMarkService decides
            // by itself whether this one is still free or costs -1 (the limits live in PlatformRules) and tells the user.
            negativeMarkService.record(claim.getRecipient(), MarkEventType.CANCELLED_APPROVED_CLAIM, claim);
            notificationService.notify(donation.getProvider(), "The claim by "
                    + claim.getRecipient().getOrganizationName() + " for \"" + donation.getFoodName()
                    + "\" was cancelled by the organization.");
        }
    }

    private RecipientOrganization findRecipient(Long recipientId) {
        return userRepository.findById(recipientId)
                .filter(RecipientOrganization.class::isInstance)
                .map(RecipientOrganization.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Only recipient organizations have claims."));
    }

    private ClaimRow toRow(DonationClaim c) {
        FoodDonation d = c.getDonation();
        return new ClaimRow(c.getClaimId(), d.getFoodName(), d.getProvider().getBusinessName(),
                c.getPickupSchedule().format(DAY_TIME), statusLabel(c.getStatus()),
                statusBadge(c.getStatus()), c.getStatusReason(),
                c.getStatus() == ClaimStatus.PENDING || c.getStatus() == ClaimStatus.APPROVED);
    }

    // The friendly status text and badge colour live here, so every page shows the same words.
    private static String statusLabel(ClaimStatus status) {
        return switch (status) {
            case PENDING -> "Waiting for the provider";
            case APPROVED -> "Approved";
            case REJECTED -> "Rejected";
            case CANCELLED -> "Cancelled";
            case COLLECTED -> "Collected";
            case COMPLETED -> "Completed";
            case MISSED -> "Pickup not confirmed";
        };
    }

    private static String statusBadge(ClaimStatus status) {
        return switch (status) {
            case PENDING -> "badge-warning";
            case APPROVED, COLLECTED, COMPLETED -> "badge-success";
            case REJECTED, CANCELLED, MISSED -> "badge-danger";
        };
    }

    // ===================== The claim page: both sides, phone numbers after approval =====================

    // Once a claim is APPROVED (and while it goes on to pickup and completion) the two sides may
    // see each other's phone number. Before approval, and after a rejection / cancel / missed pickup, they stay hidden.
    private static final List<ClaimStatus> CONTACT_VISIBLE =
            List.of(ClaimStatus.APPROVED, ClaimStatus.COLLECTED, ClaimStatus.COMPLETED);

    /**
     * Everything the claim page shows, for the person who is looking at it.
     * Only the two parties of the claim (its recipient and the donation's provider) may open it: the
     * claim id comes from the address, so without this check anyone could read any claim, with phone numbers.
     * The phone number of the OTHER side is put into the DTO only when the status allows it, so a page
     * that is not allowed to show it never even receives it.
     */
    @Transactional(readOnly = true)
    public ClaimDetails getDetails(Long viewerId, Long claimId) {
        DonationClaim c = claimRepository.findById(claimId)
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        FoodDonation d = c.getDonation();
        boolean viewerIsRecipient = c.getRecipient().getUserId().equals(viewerId);
        boolean viewerIsProvider = d.getProvider().getUserId().equals(viewerId);
        if (!viewerIsRecipient && !viewerIsProvider) {
            throw new BusinessRuleException("This claim was not found."); // same words: do not reveal it exists
        }
        boolean showContact = CONTACT_VISIBLE.contains(c.getStatus());
        // The recipient has 24 hours after the pickup to record the food inspection (InspectionService owns the rule).
        LocalDateTime deadline = InspectionService.inspectionDeadline(c);
        boolean waitingForInspection = viewerIsRecipient && c.getStatus() == ClaimStatus.COLLECTED;
        boolean inspectionOver = deadline != null && LocalDateTime.now().isAfter(deadline);
        // The other side: a recipient sees the provider; a provider sees the recipient organization.
        String otherLabel = viewerIsRecipient ? "Provider" : "Organization";
        String otherName = viewerIsRecipient ? d.getProvider().getBusinessName() : c.getRecipient().getOrganizationName();
        String otherContactPerson = viewerIsRecipient ? d.getProvider().getFullName() : c.getRecipient().getFullName();
        String otherPhone = viewerIsRecipient ? d.getProvider().getPhone() : c.getRecipient().getPhone();
        return new ClaimDetails(c.getClaimId(), d.getFoodName(),
                QUANTITY.format(d.getQuantity()) + " " + d.getQuantityUnit().getLabel(),
                statusLabel(c.getStatus()), statusBadge(c.getStatus()), c.getStatusReason(),
                c.getPickupSchedule().format(DAY_TIME),
                d.getPickupStartTime().format(DAY_TIME) + " - " + d.getPickupDeadline().format(TIME),
                d.getPickupLocation(), viewerIsProvider,
                otherLabel, otherName,
                showContact ? otherContactPerson : null,
                showContact ? otherPhone : null,
                canConfirm(c, viewerIsRecipient),
                c.getCollectionTime() == null ? null : c.getCollectionTime().format(DAY_TIME),
                confirmationText(c),
                CONFIRMABLE.contains(c.getStatus()) && isPickupNotYetDue(c)
                        ? c.getPickupSchedule().format(DAY_TIME) : null,
                waitingForInspection && !inspectionOver,
                waitingForInspection && deadline != null ? deadline.format(DAY_TIME) : null,
                viewerIsRecipient && c.getStatus() == ClaimStatus.COMPLETED && !distributionRecords.existsByClaim(c),
                viewerIsProvider && c.getStatus() == ClaimStatus.APPROVED);
    }

    // ===================== Record pickup =====================

    /** The pickup can be confirmed until this many hours after the scheduled pickup time (business rule). */
    public static final int CONFIRM_WINDOW_HOURS = 24;

    private static boolean isPickupTooLate(DonationClaim c) {
        return LocalDateTime.now().isAfter(c.getPickupSchedule().plusHours(CONFIRM_WINDOW_HOURS));
    }

    /**
     * True while the scheduled pickup time has NOT come yet. The pickup can be confirmed only FROM the pickup time
     * (until 24 hours after it): otherwise someone could "collect" food that is still hours away, and the claim
     * would be COLLECTED and completed without any pickup.
     */
    private static boolean isPickupNotYetDue(DonationClaim c) {
        return LocalDateTime.now().isBefore(c.getPickupSchedule());
    }

    // The statuses in which a side can still press "Confirm pickup". COLLECTED and COMPLETED are included on
    // purpose: after the FIRST confirmation the recipient may inspect the food quickly, and the OTHER side
    // must still be able to confirm (otherwise they would get an unfair "missed confirmation").
    private static final List<ClaimStatus> CONFIRMABLE =
            List.of(ClaimStatus.APPROVED, ClaimStatus.COLLECTED, ClaimStatus.COMPLETED);

    /**
     * Pickup CROSS-CONFIRMATION (business rule): on an approved claim BOTH sides have a "Confirm pickup"
     * button, usable FROM the scheduled pickup time until 24 hours after it. The FIRST confirmation makes the claim
     * COLLECTED (and saves collectionTime); the second one only adds the other side's mark, so the page can
     * say "Confirmed by both" or "Confirmed by the recipient only" / "... provider only".
     *
     * Checks on the server, because the claim id comes from the address:
     *  - the person is the claim's recipient or the donation's provider (and which one decides which column is set)
     *  - the claim is in a confirmable status and still inside the 24-hour window
     *  - that side has not confirmed already (a double click or an old page cannot confirm twice)
     * The donation stays CLAIMED; it becomes COMPLETED later, after the food inspection.
     */
    @Transactional
    public void confirmPickup(Long userId, Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId)
                .filter(c -> c.getRecipient().getUserId().equals(userId)
                        || c.getDonation().getProvider().getUserId().equals(userId))
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        if (!CONFIRMABLE.contains(claim.getStatus())) {
            throw new BusinessRuleException("The pickup can be confirmed only for an approved claim.");
        }
        if (isPickupNotYetDue(claim)) {
            throw new BusinessRuleException("The pickup can be confirmed from the scheduled pickup time ("
                    + claim.getPickupSchedule().format(DAY_TIME) + ").");
        }
        if (isPickupTooLate(claim)) {
            throw new BusinessRuleException("The pickup time passed more than " + CONFIRM_WINDOW_HOURS
                    + " hours ago, so the pickup can no longer be confirmed.");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean isRecipient = claim.getRecipient().getUserId().equals(userId);
        if (isRecipient) {
            if (claim.getRecipientConfirmedAt() != null) {
                throw new BusinessRuleException("You have already confirmed this pickup.");
            }
            claim.setRecipientConfirmedAt(now);
        } else {
            if (claim.getProviderConfirmedAt() != null) {
                throw new BusinessRuleException("You have already confirmed this pickup.");
            }
            claim.setProviderConfirmedAt(now);
        }
        if (claim.getStatus() == ClaimStatus.APPROVED) { // the FIRST confirmation
            claim.setStatus(ClaimStatus.COLLECTED);
            claim.setCollectionTime(now);
        }
        claimRepository.save(claim);
    }

    /** Shows the "Confirm pickup" button: this side has not confirmed yet, the status allows it, window still open. */
    private static boolean canConfirm(DonationClaim c, boolean viewerIsRecipient) {
        boolean alreadyConfirmed = viewerIsRecipient ? c.getRecipientConfirmedAt() != null
                : c.getProviderConfirmedAt() != null;
        return CONFIRMABLE.contains(c.getStatus()) && !alreadyConfirmed
                && !isPickupNotYetDue(c) && !isPickupTooLate(c);
    }

    /** The sentence under "Pickup confirmation" on the claim page, or null while nobody has confirmed. */
    private static String confirmationText(DonationClaim c) {
        boolean recipient = c.getRecipientConfirmedAt() != null;
        boolean provider = c.getProviderConfirmedAt() != null;
        if (recipient && provider) {
            return "Confirmed by both";
        }
        if (recipient) {
            return "Confirmed by the recipient only";
        }
        if (provider) {
            return "Confirmed by the provider only";
        }
        return null;
    }

    /**
     * Provider's approved claims (to open their claim page and see the recipient's phone), plus the claims whose
     * pickup the provider still has to confirm. The recipient's confirmation already makes a claim COLLECTED (and
     * the inspection makes it COMPLETED), so listing only APPROVED ones would hide the provider's own button.
     */
    @Transactional(readOnly = true)
    public List<ProviderClaimRow> listApprovedForProvider(Long providerId) {
        FoodProvider provider = findProvider(providerId);
        return claimRepository.findByDonationProviderAndStatusInOrderByPickupScheduleAsc(provider, CONFIRMABLE)
                .stream()
                .filter(c -> c.getStatus() == ClaimStatus.APPROVED
                        || (c.getProviderConfirmedAt() == null && !isPickupTooLate(c)))
                .map(this::toProviderRow)
                .toList();
    }

    // ===================== Provider side: review claims =====================

    /** "Claims to review": PENDING claims on this provider's donations, earliest pickup time first. */
    @Transactional(readOnly = true)
    public List<ProviderClaimRow> listPendingForProvider(Long providerId) {
        FoodProvider provider = findProvider(providerId);
        return claimRepository.findByDonationProviderAndStatusOrderByPickupScheduleAsc(provider, ClaimStatus.PENDING)
                .stream().map(this::toProviderRow).toList();
    }

    /**
     * The provider accepts a claim: the claim becomes APPROVED, the donation becomes CLAIMED (through
     * DonationService), and both sides are notified.
     */
    @Transactional
    public void approve(Long providerId, Long claimId) {
        DonationClaim claim = findOwnPendingClaim(providerId, claimId);
        FoodDonation donation = claim.getDonation();
        // The donation could have been cancelled or expired while the claim was waiting.
        if (donation.getStatus() != DonationStatus.AVAILABLE) {
            throw new BusinessRuleException("This donation is no longer available, so the claim cannot be approved.");
        }
        // The provider must answer within 1 hour of the claim, or before the pickup time if that comes first.
        // After that the system closes the claim, so approving now would race with the 5-minute job.
        if (!LocalDateTime.now().isBefore(answerDeadline(claim))) {
            throw new BusinessRuleException("The time to answer this claim is over. "
                    + "The system will close it; the organization can claim again.");
        }
        claim.setStatus(ClaimStatus.APPROVED);
        claim.setStatusReason(null);
        claimRepository.save(claim);
        donationService.markClaimed(donation);

        String food = donation.getFoodName();
        String time = claim.getPickupSchedule().format(DAY_TIME);
        notificationService.notify(claim.getRecipient(),
                "Your claim for \"" + food + "\" was approved. Pickup: " + time + ".");
        notificationService.notify(donation.getProvider(),
                "You approved the claim by " + claim.getRecipient().getOrganizationName()
                        + " for \"" + food + "\". Pickup: " + time + ".");
    }

    /** The provider refuses a claim. A written reason is REQUIRED; the recipient is notified with it. */
    @Transactional
    public void reject(Long providerId, Long claimId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Please write a reason for rejecting the claim.");
        }
        String cleanReason = reason.trim();
        if (cleanReason.length() > 500) { // same as the status_reason column
            throw new BusinessRuleException("The reason must be at most 500 characters.");
        }
        DonationClaim claim = findOwnPendingClaim(providerId, claimId);
        claim.setStatus(ClaimStatus.REJECTED);
        claim.setStatusReason(cleanReason);
        claimRepository.save(claim);
        // The donation stays AVAILABLE, so another organization can claim it.
        notificationService.notify(claim.getRecipient(),
                "Your claim for \"" + claim.getDonation().getFoodName() + "\" was rejected. Reason: " + cleanReason);
    }

    /**
     * The provider cancels a donation AFTER approving a claim on it (business rule "Claim flow"): allowed, but the
     * recipient was counting on the food, so a written reason is REQUIRED and the provider gets a negative mark.
     * Possible only while the claim is APPROVED (nothing was picked up yet). Everything happens in ONE transaction,
     * so nothing is half done:
     *   1. DonationService.cancelAfterApproval: the donation becomes CANCELLED (it is NOT put back on the list;
     *      the provider no longer has the food). It also checks the reason and that the donation is CLAIMED.
     *   2. the claim becomes CANCELLED with the reason, 3. the recipient is notified, 4. the provider's mark.
     * After the pickup, a problem is settled through a dispute, not by cancelling.
     */
    @Transactional
    public void cancelByProvider(Long providerId, Long claimId, String reason) {
        DonationClaim claim = claimRepository.findById(claimId)
                .filter(c -> c.getDonation().getProvider().getUserId().equals(providerId))
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        if (claim.getStatus() != ClaimStatus.APPROVED) {
            throw new BusinessRuleException("You can cancel only an approved claim whose pickup is not confirmed yet. "
                    + "If there is a problem after the pickup, please report it.");
        }
        FoodDonation donation = claim.getDonation();
        donationService.cancelAfterApproval(donation, reason); // throws a clear message for the page if not OK

        String note = reason.trim(); // cancelAfterApproval already refused an empty or too long reason
        claim.setStatus(ClaimStatus.CANCELLED);
        claim.setStatusReason("Cancelled by the provider: " + note);
        claimRepository.save(claim);

        notificationService.notify(claim.getRecipient(), "The provider cancelled the donation \""
                + donation.getFoodName() + "\" after approving your claim. Reason: " + note);
        negativeMarkService.record(donation.getProvider(), MarkEventType.CANCELLED_AFTER_APPROVAL, claim);
    }

    /**
     * Loads a claim for a provider's decision. The claim id comes from the address, so we check that
     * the claim is on THIS provider's donation (nobody can decide on another provider's claims) and
     * that it is still PENDING (a double click or an old page cannot decide it twice).
     */
    private DonationClaim findOwnPendingClaim(Long providerId, Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId)
                .filter(c -> c.getDonation().getProvider().getUserId().equals(providerId))
                .orElseThrow(() -> new BusinessRuleException("This claim was not found."));
        if (claim.getStatus() != ClaimStatus.PENDING) {
            throw new BusinessRuleException("This claim has already been decided or cancelled.");
        }
        return claim;
    }

    private FoodProvider findProvider(Long providerId) {
        return userRepository.findById(providerId)
                .filter(FoodProvider.class::isInstance)
                .map(FoodProvider.class::cast)
                .orElseThrow(() -> new BusinessRuleException("Only food providers can review claims."));
    }

    private ProviderClaimRow toProviderRow(DonationClaim c) {
        FoodDonation d = c.getDonation();
        ActivityLabel activity = ActivityLabel.of(c.getRecipient().getLastLoginAt());
        return new ProviderClaimRow(c.getClaimId(), d.getFoodName(),
                QUANTITY.format(d.getQuantity()) + " " + d.getQuantityUnit().getLabel(),
                c.getRecipient().getOrganizationName(), activity.label(), activity.badgeClass(),
                c.getPickupSchedule().format(DAY_TIME),
                d.getPickupStartTime().format(DAY_TIME) + " - " + d.getPickupDeadline().format(TIME));
    }

    // ===================== Timed rules, run by ClaimTimeJob every 5 minutes (part 6) =====================
    //
    // The job first asks for the IDs of the claims that are overdue, then handles them ONE BY ONE, each in
    // its own transaction. So if one claim fails, the others are still handled and nothing is half-saved.
    // Each handler re-checks the claim: between the list and the handler a person may have acted (for
    // example the provider approved at the last second), and then the claim is simply skipped.

    /** The provider has this many hours to answer a claim (business rule "Provider answer deadline"). */
    public static final int PROVIDER_ANSWER_HOURS = 1;

    /**
     * The moment a PENDING claim must be answered by: 1 hour after it was submitted OR the chosen pickup
     * time, whichever comes FIRST. (A claim for a pickup in 20 minutes cannot wait a whole hour.)
     */
    private static LocalDateTime answerDeadline(DonationClaim claim) {
        LocalDateTime oneHourAfterClaim = claim.getClaimDate().plusHours(PROVIDER_ANSWER_HOURS);
        return oneHourAfterClaim.isBefore(claim.getPickupSchedule()) ? oneHourAfterClaim : claim.getPickupSchedule();
    }

    /** PENDING claims whose answer deadline has passed: the provider did not respond in time. */
    @Transactional(readOnly = true)
    public List<Long> findUnansweredClaimIds() {
        LocalDateTime now = LocalDateTime.now();
        // The deadline is a calculation (the earlier of two times), so it is checked here in Java. There are
        // only a few PENDING claims at any moment, so reading them all every 5 minutes is cheap.
        return claimRepository.findByStatus(ClaimStatus.PENDING).stream()
                .filter(c -> !now.isBefore(answerDeadline(c)))
                .map(DonationClaim::getClaimId)
                .toList();
    }

    /**
     * Closes a claim the provider did not answer in time: CANCELLED with a reason, BOTH sides are notified,
     * and the recipient gets NO mark (they did nothing wrong). The food goes back on the list through
     * DonationService.returnToList, which runs the eligibility check again (business rule "Back on the list").
     */
    @Transactional
    public void cancelUnanswered(Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId).orElse(null);
        if (claim == null || claim.getStatus() != ClaimStatus.PENDING
                || LocalDateTime.now().isBefore(answerDeadline(claim))) {
            return; // decided or changed in the meantime: nothing to do
        }
        claim.setStatus(ClaimStatus.CANCELLED);
        claim.setStatusReason("The provider did not respond in time");
        claimRepository.save(claim);

        FoodDonation donation = claim.getDonation();
        donationService.returnToList(donation);

        // An unanswered claim counts against the PROVIDER (free up to the limit in PlatformRules, then -1).
        // The recipient never gets a mark here.
        negativeMarkService.record(donation.getProvider(), MarkEventType.UNANSWERED_CLAIM, claim);
        String food = donation.getFoodName();
        notificationService.notify(claim.getRecipient(), "Your claim for \"" + food
                + "\" was closed because the provider did not respond in time. You have no negative mark.");
        notificationService.notify(donation.getProvider(), "The claim by "
                + claim.getRecipient().getOrganizationName() + " for \"" + food
                + "\" was closed because you did not respond in time.");
    }

    //
    // The NEW 24-hour pickup confirmation rules:
    //   1. APPROVED and NEITHER side confirmed within 24 hours of the pickup time -> MISSED ("Pickup not
    //      confirmed"); both are notified; the donation is NOT relisted but becomes EXPIRED (markPickupMissed);
    //      a real no-show is settled in a dispute.
    //   2. One side confirmed and the other did not within 24 hours -> the other side has a MISSED CONFIRMATION
    //      (notified; counted once, using confirmationCheckedAt).

    /** APPROVED claims where nobody confirmed and the 24-hour window after the pickup time is over. */
    @Transactional(readOnly = true)
    public List<Long> findUnconfirmedClaimIds() {
        return claimRepository.findByStatus(ClaimStatus.APPROVED).stream()
                .filter(ClaimService::isPickupTooLate)
                .map(DonationClaim::getClaimId)
                .toList();
    }

    /**
     * Neither side confirmed in time: the claim becomes MISSED, both are notified, and the donation is NOT put back
     * on the list. It becomes EXPIRED through DonationService.markPickupMissed, because
     * nobody can say where the food is any more; without that call it would stay CLAIMED forever.
     */
    @Transactional
    public void markPickupNotConfirmed(Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId).orElse(null);
        if (claim == null || claim.getStatus() != ClaimStatus.APPROVED || !isPickupTooLate(claim)) {
            return; // someone confirmed in the meantime: nothing to do
        }
        claim.setStatus(ClaimStatus.MISSED);
        claim.setStatusReason("Neither side confirmed the pickup within " + CONFIRM_WINDOW_HOURS
                + " hours of the scheduled time");
        claim.setConfirmationCheckedAt(LocalDateTime.now());
        claimRepository.save(claim);

        // "Neither side confirmed" counts for BOTH sides: two calls, one per side.
        FoodDonation donation = claim.getDonation();
        donationService.markPickupMissed(donation); // CLAIMED -> EXPIRED with a reason (not relisted)
        negativeMarkService.record(claim.getRecipient(), MarkEventType.PICKUP_NOT_CONFIRMED, claim);
        negativeMarkService.record(donation.getProvider(), MarkEventType.PICKUP_NOT_CONFIRMED, claim);
        String message = "The pickup of \"" + donation.getFoodName() + "\" was not confirmed by either side "
                + "within " + CONFIRM_WINDOW_HOURS + " hours. If the food was not handed over, please report a dispute.";
        notificationService.notify(claim.getRecipient(), message);
        notificationService.notify(donation.getProvider(), message);
    }

    /** Claims that were picked up (COLLECTED / COMPLETED) whose 24-hour window is over and not yet looked at. */
    @Transactional(readOnly = true)
    public List<Long> findClaimsToCheckConfirmationIds() {
        return claimRepository.findByStatusInAndConfirmationCheckedAtIsNull(
                        List.of(ClaimStatus.COLLECTED, ClaimStatus.COMPLETED)).stream()
                .filter(ClaimService::isPickupTooLate)
                .map(DonationClaim::getClaimId)
                .toList();
    }

    /**
     * The window is over for a claim that had at least one confirmation. If only ONE side confirmed, the
     * other side had a MISSED CONFIRMATION: it is told. confirmationCheckedAt makes sure this happens once.
     */
    @Transactional
    public void checkConfirmation(Long claimId) {
        DonationClaim claim = claimRepository.findById(claimId).orElse(null);
        if (claim == null || claim.getConfirmationCheckedAt() != null || !isPickupTooLate(claim)) {
            return;
        }
        claim.setConfirmationCheckedAt(LocalDateTime.now());
        claimRepository.save(claim);

        boolean recipient = claim.getRecipientConfirmedAt() != null;
        boolean provider = claim.getProviderConfirmedAt() != null;
        // The side that did NOT confirm has a missed confirmation. NegativeMarkService decides if it is still free
        // or costs -1, and it sends the notification itself, so no message is written here.
        if (recipient && !provider) {
            negativeMarkService.record(claim.getDonation().getProvider(), MarkEventType.MISSED_CONFIRMATION, claim);
        } else if (provider && !recipient) {
            negativeMarkService.record(claim.getRecipient(), MarkEventType.MISSED_CONFIRMATION, claim);
        }
        // Both confirmed: nothing to report.
    }
}
