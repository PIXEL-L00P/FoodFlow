package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.DisputeViews.ClaimOption;
import com.foodflow.foodflow_server.dto.DisputeViews.DisputeCase;
import com.foodflow.foodflow_server.dto.DisputeViews.DisputeView;
import com.foodflow.foodflow_server.dto.DisputeViews.Party;
import com.foodflow.foodflow_server.dto.DisputeViews.TimelineEntry;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.ClaimStatus;
import com.foodflow.foodflow_server.model.Dispute;
import com.foodflow.foodflow_server.model.DisputeStatus;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodDonation;
import com.foodflow.foodflow_server.model.ClaimParty;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.ClaimLookupRepository;
import com.foodflow.foodflow_server.repository.DisputeRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * DISPUTES.
 *
 *   report   the provider or the recipient of a claim describes the problem (+ optional photo, JPG/PNG)
 *   reply    the OTHER side writes one answer
 *   resolve  an administrator writes the REQUIRED resolution notes and may add or
 *            remove ONE negative mark on either side (e.g. a no-show) through NegativeMarkService
 *
 * Only the two sides of the claim (and administrators) can see a dispute. Admins never change the claim's or the
 * donation's status here: a dispute only decides marks and leaves a written record.
 */
@Service
public class DisputeService {

    private static final DateTimeFormatter DAY_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final String PHOTO_FOLDER = "disputes";

    /** What the admin can do with marks when resolving (the dropdown on the admin page). */
    public enum MarkChoice { NONE, REPORTER_ADD, REPORTER_REMOVE, OTHER_ADD, OTHER_REMOVE }

    private final DisputeRepository disputeRepository;
    private final ClaimLookupRepository claimLookup;
    private final UserRepository userRepository;
    private final AdministratorRepository administratorRepository;
    private final DocumentStorageService storage;
    private final NotificationService notificationService;
    private final NegativeMarkService negativeMarkService;

    public DisputeService(DisputeRepository disputeRepository, ClaimLookupRepository claimLookup,
                          UserRepository userRepository, AdministratorRepository administratorRepository,
                          DocumentStorageService storage, NotificationService notificationService,
                          NegativeMarkService negativeMarkService) {
        this.disputeRepository = disputeRepository;
        this.claimLookup = claimLookup;
        this.userRepository = userRepository;
        this.administratorRepository = administratorRepository;
        this.storage = storage;
        this.notificationService = notificationService;
        this.negativeMarkService = negativeMarkService;
    }

    // ===================== the two sides =====================

    /** The claims this user may report: theirs as recipient or provider, except still-PENDING ones. */
    @Transactional(readOnly = true)
    public List<ClaimOption> claimOptions(Long userId) {
        return claimLookup.findForParty(userId, ClaimStatus.PENDING).stream()
                .map(c -> new ClaimOption(c.getClaimId(), claimLabel(c)))
                .toList();
    }

    /** @return the new dispute's id */
    @Transactional
    public Long report(Long userId, Long claimId, String description, MultipartFile photo) {
        String text = requireText(description, 1000, "Please describe what went wrong");
        String photoProblem = storage.findPhotoProblem(photo);
        if (photoProblem != null) {
            throw new BusinessRuleException(photoProblem);
        }
        if (claimId == null) {
            throw new BusinessRuleException("Please choose the claim this is about");
        }
        DonationClaim claim = claimLookup.findById(claimId)
                .orElseThrow(() -> new BusinessRuleException("Claim not found"));
        User reporter = userRepository.findById(userId).orElseThrow(() -> new BusinessRuleException("Account not found"));
        User provider = claim.getDonation().getProvider();
        User recipient = claim.getRecipient();
        User other;
        if (provider.getUserId().equals(userId)) {
            other = recipient;
        } else if (recipient.getUserId().equals(userId)) {
            other = provider;
        } else {
            throw new BusinessRuleException("Claim not found"); // not their claim: don't reveal it exists
        }
        if (claim.getStatus() == ClaimStatus.PENDING) {
            throw new BusinessRuleException("This claim is still waiting for an answer; you can't report it yet");
        }
        if (disputeRepository.existsByClaimAndStatus(claim, DisputeStatus.OPEN)) {
            throw new BusinessRuleException("There is already an open dispute about this claim");
        }

        StoredDocument saved = null;
        if (DocumentStorageService.hasFile(photo)) {
            try {
                saved = storage.store(photo, PHOTO_FOLDER);
            } catch (IOException e) {
                throw new BusinessRuleException("The photo could not be saved. Please try again.");
            }
        }
        Dispute dispute = disputeRepository.save(new Dispute(claim, reporter, other, text,
                saved == null ? null : saved.path(), saved == null ? null : saved.originalName(), LocalDateTime.now()));

        notificationService.notify(other, nameOf(reporter) + " reported a problem about claim #" + claim.getClaimId()
                + ". You can read it and reply on the \"My disputes\" page.");
        for (Administrator admin : administratorRepository.findAll()) {
            if (admin.getAccountStatus() == AccountStatus.ACTIVE) {
                notificationService.notify(admin, "New dispute #" + dispute.getDisputeId() + " about claim #"
                        + claim.getClaimId() + " is waiting for a decision.");
            }
        }
        return dispute.getDisputeId();
    }

    /** "My disputes": the ones I reported and the ones about me. */
    @Transactional(readOnly = true)
    public List<DisputeView> listMine(Long userId) {
        return disputeRepository.findForUser(userId).stream().map(d -> toView(d, userId)).toList();
    }

    /** One dispute, only for its two sides. */
    @Transactional(readOnly = true)
    public DisputeView getForParty(Long userId, Long disputeId) {
        return toView(findForParty(userId, disputeId), userId);
    }

    /** The other side's ONE reply, while the dispute is open. */
    @Transactional
    public void reply(Long userId, Long disputeId, String text) {
        Dispute d = findForParty(userId, disputeId);
        if (!d.getOtherParty().getUserId().equals(userId)) {
            throw new BusinessRuleException("Only the other side can reply");
        }
        if (d.getStatus() != DisputeStatus.OPEN) {
            throw new BusinessRuleException("This dispute is already resolved");
        }
        if (d.getReply() != null) {
            throw new BusinessRuleException("You have already replied");
        }
        d.addReply(requireText(text, 1000, "Please write your reply"), LocalDateTime.now());
        notificationService.notify(d.getReportedBy(), nameOf(d.getOtherParty()) + " replied to your dispute #"
                + d.getDisputeId() + ".");
    }

    /** The photo, for the two sides. */
    @Transactional(readOnly = true)
    public StoredDocument photoForParty(Long userId, Long disputeId) {
        return photoOf(findForParty(userId, disputeId));
    }

    // ===================== administrators =====================

    @Transactional(readOnly = true)
    public List<DisputeView> listOpen() {
        return disputeRepository.findByStatusOrderByCreatedAtAsc(DisputeStatus.OPEN).stream()
                .map(d -> toView(d, null)).toList();
    }

    @Transactional(readOnly = true)
    public List<DisputeView> listResolved() {
        return disputeRepository.findTop30ByStatusOrderByResolvedAtDesc(DisputeStatus.RESOLVED).stream()
                .map(d -> toView(d, null)).toList();
    }

    @Transactional(readOnly = true)
    public long countOpen() {
        return disputeRepository.countByStatus(DisputeStatus.OPEN);
    }

    /** Everything to decide: the dispute, the claim timeline and both sides (contact, activity, marks). */
    @Transactional(readOnly = true)
    public DisputeCase getCase(Long disputeId) {
        Dispute d = find(disputeId);
        return new DisputeCase(toView(d, null), timeline(d.getClaim()), party(d.getReportedBy()), party(d.getOtherParty()));
    }

    @Transactional(readOnly = true)
    public StoredDocument photoForAdmin(Long disputeId) {
        return photoOf(find(disputeId));
    }

    /**
     * Resolves the dispute: notes are REQUIRED (both sides read them). Optionally ONE mark is added or removed on
     * one side, through NegativeMarkService (recorded with the admin and "Dispute #x: notes" as the reason).
     */
    @Transactional
    public void resolve(Long adminId, Long disputeId, String notes, MarkChoice markChoice) {
        String text = requireText(notes, 1000, "Please write the resolution notes (both sides will read them)");
        Dispute d = find(disputeId);
        if (d.getStatus() != DisputeStatus.OPEN) {
            throw new BusinessRuleException("This dispute is already resolved");
        }
        Administrator admin = administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));
        MarkChoice choice = markChoice == null ? MarkChoice.NONE : markChoice;
        String markReason = "Dispute #" + d.getDisputeId() + ": " + text;
        if (markReason.length() > 400) {
            markReason = markReason.substring(0, 397) + "...";
        }
        switch (choice) {
            case REPORTER_ADD -> negativeMarkService.adjust(adminId, d.getReportedBy().getUserId(), true, markReason);
            case REPORTER_REMOVE -> negativeMarkService.adjust(adminId, d.getReportedBy().getUserId(), false, markReason);
            case OTHER_ADD -> negativeMarkService.adjust(adminId, d.getOtherParty().getUserId(), true, markReason);
            case OTHER_REMOVE -> negativeMarkService.adjust(adminId, d.getOtherParty().getUserId(), false, markReason);
            case NONE -> { }
        }
        d.resolve(text, admin, LocalDateTime.now());
        String message = "Dispute #" + d.getDisputeId() + " about claim #" + d.getClaim().getClaimId()
                + " was resolved by an administrator: " + text;
        notificationService.notify(d.getReportedBy(), message);
        notificationService.notify(d.getOtherParty(), message);
    }

    // ===================== helpers =====================

    private Dispute find(Long disputeId) {
        return disputeRepository.findById(disputeId).orElseThrow(() -> new BusinessRuleException("Dispute not found"));
    }

    private Dispute findForParty(Long userId, Long disputeId) {
        Dispute d = find(disputeId);
        if (!d.getReportedBy().getUserId().equals(userId) && !d.getOtherParty().getUserId().equals(userId)) {
            throw new BusinessRuleException("Dispute not found"); // same message: don't reveal other people's disputes
        }
        return d;
    }

    private StoredDocument photoOf(Dispute d) {
        if (d.getPhotoPath() == null) {
            throw new BusinessRuleException("This dispute has no photo");
        }
        return new StoredDocument(d.getPhotoPath(), d.getPhotoOriginalName());
    }

    /** The facts of the claim in time order, for the admin. Only what is recorded; nothing is guessed. */
    private List<TimelineEntry> timeline(DonationClaim c) {
        FoodDonation donation = c.getDonation();
        List<TimelineEntry> list = new ArrayList<>();
        list.add(new TimelineEntry(fmt(donation.getCreatedAt()), "Donation \"" + donation.getFoodName() + "\" posted"
                + " (pickup " + fmt(donation.getPickupStartTime()) + " - " + fmt(donation.getPickupDeadline())
                + ", expires " + fmt(donation.getExpiryTime()) + ")"));
        list.add(new TimelineEntry(fmt(c.getClaimDate()), "Claim submitted for pickup at " + fmt(c.getPickupSchedule())
                + (c.isUrgent() ? " (urgent: " + c.getUrgentReason() + ")" : "")));
        if (c.getCollectionTime() != null) {
            list.add(new TimelineEntry(fmt(c.getCollectionTime()), "Pickup recorded"));
        }
        if (c.getReceiptTime() != null) {
            list.add(new TimelineEntry(fmt(c.getReceiptTime()), "Receipt confirmed"));
        }
        list.add(new TimelineEntry("Now", "Claim status: " + c.getStatus().name().toLowerCase(Locale.ROOT)
                + (c.getStatusReason() != null ? " (" + c.getStatusReason() + ")" : "")));
        return list;
    }

    private Party party(User userOrProxy) {
        User u = NegativeMarkService.real(userOrProxy); // the real provider/recipient, not Hibernate's stand-in
        int marks = u instanceof ClaimParty party ? party.getNegativeMarkCount() : 0; // ClaimParty: both sides have marks
        return new Party(u.getUserId(), nameOf(u), u instanceof FoodProvider ? "Food provider" : "Recipient",
                u.getFullName(), u.getPhone(), u.getEmail(), ActivityLabel.of(u.getLastLoginAt()), marks);
    }

    private DisputeView toView(Dispute d, Long viewerId) {
        boolean canReply = viewerId != null && d.getOtherParty().getUserId().equals(viewerId)
                && d.getStatus() == DisputeStatus.OPEN && d.getReply() == null;
        return new DisputeView(d.getDisputeId(), d.getClaim().getClaimId(), claimLabel(d.getClaim()),
                d.getStatus().name(), d.getStatus().getLabel(),
                d.getReportedBy().getUserId(), nameOf(d.getReportedBy()), roleOf(d.getReportedBy()),
                d.getOtherParty().getUserId(), nameOf(d.getOtherParty()), roleOf(d.getOtherParty()),
                d.getDescription(), d.getPhotoPath() != null, fmt(d.getCreatedAt()),
                d.getReply(), fmt(d.getRepliedAt()),
                d.getResolutionNotes(), resolverName(d, viewerId),
                fmt(d.getResolvedAt()), canReply);
    }

    /*
     * Who decided: the two sides of the dispute see "a FoodFlow administrator", never the
     * person's name, so an unhappy user can't go after one administrator personally. The decision belongs to the
     * platform. Administrators' own pages (viewerId == null) still show the real name; it is always recorded in
     * resolved_by_admin_id, so nobody's decision is anonymous inside the team.
     */
    private static String resolverName(Dispute d, Long viewerId) {
        if (d.getResolvedBy() == null) {
            return null;
        }
        return viewerId == null ? d.getResolvedBy().getFullName() : "a FoodFlow administrator";
    }

    private static String claimLabel(DonationClaim c) {
        return "Claim #" + c.getClaimId() + " · " + c.getDonation().getFoodName() + " · "
                + c.getRecipient().getOrganizationName() + " · " + c.getClaimDate().format(DAY) + " · "
                + c.getStatus().name().charAt(0) + c.getStatus().name().substring(1).toLowerCase(Locale.ROOT);
    }

    // The links reportedBy / otherParty are typed User, so Hibernate may hand us a stand-in ("proxy");
    // NegativeMarkService.real(...) gives the actual provider/recipient object before "instanceof".
    private static String nameOf(User userOrProxy) {
        User u = NegativeMarkService.real(userOrProxy);
        // ClaimParty: a provider gives its business name, a recipient its organization name.
        return u instanceof ClaimParty party ? party.getDisplayName() : u.getFullName();
    }

    private static String roleOf(User userOrProxy) {
        return NegativeMarkService.real(userOrProxy) instanceof FoodProvider ? "Food provider" : "Recipient";
    }

    private static String fmt(LocalDateTime t) {
        return t == null ? null : t.format(DAY_TIME);
    }

    private static String requireText(String text, int max, String message) {
        if (text == null || text.isBlank()) {
            throw new BusinessRuleException(message);
        }
        if (text.trim().length() > max) {
            throw new BusinessRuleException("Please keep it under " + max + " characters");
        }
        return text.trim();
    }
}
