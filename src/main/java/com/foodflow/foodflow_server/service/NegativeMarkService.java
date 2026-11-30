package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.MarkEventView;
import com.foodflow.foodflow_server.dto.MarkSummary;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.DonationClaim;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.MarkEvent;
import com.foodflow.foodflow_server.model.MarkEventType;
import com.foodflow.foodflow_server.model.Member;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.MarkEventRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.hibernate.Hibernate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * NEGATIVE MARKS (business rule "Negative marks"). The limits are in PlatformRules.
 *
 * The claim code calls record(user, type, claim) at each claim event, e.g.
 *   negativeMarkService.record(claim.getRecipient(), MarkEventType.CANCELLED_APPROVED_CLAIM, claim);
 *   negativeMarkService.record(provider, MarkEventType.UNANSWERED_CLAIM, claim);
 * This service decides whether that event is still free or costs a mark. The claim code never changes
 * negativeMarkCount itself.
 *
 * How the counting works: every event is saved as a row (mark_event). For a new event we count this
 * user's rows of the same COUNTER in the last 30 days, INCLUDING the new one. If that number is bigger than
 * the free limit (e.g. 5 > 4), the event costs one whole mark. So the 1st-4th are free, the 5th, 6th ... cost -1.
 * A counter is normally one type; the two kinds of missed pickup confirmation share one (MarkEventType.countedAs).
 *
 * Admins can add or remove a mark with a REQUIRED reason (recorded who and when); they never change
 * claim or donation statuses by hand.
 */
@Service
public class NegativeMarkService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    private final MarkEventRepository markEventRepository;
    private final UserRepository userRepository;
    private final AdministratorRepository administratorRepository;
    private final NotificationService notificationService;

    public NegativeMarkService(MarkEventRepository markEventRepository, UserRepository userRepository,
                               AdministratorRepository administratorRepository, NotificationService notificationService) {
        this.markEventRepository = markEventRepository;
        this.userRepository = userRepository;
        this.administratorRepository = administratorRepository;
        this.notificationService = notificationService;
    }

    /**
     * Records one counted event and gives a mark if the free limit is passed.
     * Joins the caller's transaction: if the claim action fails, the event isn't kept either.
     * @param claim the claim it is about (may be null)
     * @return true if this event cost a negative mark
     */
    @Transactional
    public boolean record(User userOrProxy, MarkEventType type, DonationClaim claim) {
        User user = real(userOrProxy);
        if (!type.isCounted()) {
            throw new IllegalArgumentException("Admin adjustments go through adjust(...), not record(...)");
        }
        boolean provider = user instanceof FoodProvider;
        if (!(user instanceof Member)
                || (provider && !type.appliesToProvider()) || (!provider && !type.appliesToRecipient())) {
            // A programming mistake (e.g. a provider-only rule used for a recipient): fail loudly.
            throw new IllegalArgumentException(type + " does not apply to this kind of account");
        }
        LocalDateTime now = LocalDateTime.now();
        long before = countInWindow(user.getUserId(), type, now);
        long thisOne = before + 1;                       // the event happening now
        boolean markGiven = thisOne > type.getFree();

        markEventRepository.save(new MarkEvent(user, type, markGiven, claim, null, null, now));
        if (markGiven) {
            setMarks(user, marksOf(user) + PlatformRules.MARK);
            notificationService.notify(user, "You received a negative mark: " + type.countedAs().getLabel().toLowerCase(Locale.ROOT)
                    + " (" + thisOne + " in the last " + PlatformRules.WINDOW_DAYS + " days"
                    + (type.getFree() > 0 ? "; " + type.getFree() + " are free" : "") + "). See \"My negative marks\" on your profile.");
        } else if (thisOne == type.getFree()) {
            // A friendly warning BEFORE a mark: that was the last free one.
            notificationService.notify(user, "Please note: that was your last free one for \""
                    + type.countedAs().getLabel().toLowerCase(Locale.ROOT) + "\" in the last " + PlatformRules.WINDOW_DAYS
                    + " days. The next one gives a negative mark.");
        }
        return markGiven;
    }

    /**
     * An administrator adds or removes one mark.
     * The reason is REQUIRED; who and when is recorded; the user is notified.
     */
    @Transactional
    public void adjust(Long adminId, Long userId, boolean add, String reason) {
        String note = reason == null ? "" : reason.trim();
        if (note.isEmpty()) {
            throw new BusinessRuleException("Please write the reason (the user will see it)");
        }
        if (note.length() > 400) {
            throw new BusinessRuleException("Please keep the reason under 400 characters");
        }
        User user = findMarkable(userId);
        Administrator admin = administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));
        int marks = marksOf(user);
        if (!add && marks == 0) {
            throw new BusinessRuleException("This account has no negative marks to remove");
        }
        setMarks(user, add ? marks + PlatformRules.MARK : marks - PlatformRules.MARK);
        markEventRepository.save(new MarkEvent(user, add ? MarkEventType.ADMIN_ADDED : MarkEventType.ADMIN_REMOVED,
                true, null, admin, note, LocalDateTime.now()));
        notificationService.notify(user, add
                ? "An administrator gave you a negative mark. Reason: " + note
                : "An administrator removed one of your negative marks. Reason: " + note);
    }

    /** "My negative marks" (profile) and the admin's marks page: the total + one counter per rule. */
    @Transactional(readOnly = true)
    public MarkSummary summaryFor(Long userId) {
        User user = findMarkable(userId);
        boolean provider = user instanceof FoodProvider;
        LocalDateTime now = LocalDateTime.now();
        List<MarkSummary.Counter> counters = Arrays.stream(MarkEventType.values())
                .filter(MarkEventType::isCounted)
                .filter(t -> t.countedAs() == t)   // one line per counter, not per type
                .filter(t -> provider ? t.appliesToProvider() : t.appliesToRecipient())
                .map(t -> {
                    long used = countInWindow(userId, t, now);
                    // "2 of 4 free" while still inside the free ones; "6 (4 free, 2 cost a mark)" after that.
                    String text = t.getFree() == 0
                            ? used + " (each one costs a mark)"
                            : used <= t.getFree()
                                    ? used + " of " + t.getFree() + " free"
                                    : used + " (" + t.getFree() + " free, " + (used - t.getFree()) + " cost a mark)";
                    // Amber only when the free ones are used up (a rule with 0 free would otherwise always be amber).
                    boolean atRisk = t.getFree() > 0 && used >= t.getFree();
                    return new MarkSummary.Counter(t.getLabel(), used, t.getFree(), text, atRisk);
                }).toList();
        String name = ((Member) user).getDisplayName(); // ClaimParty: business or organization name
        return new MarkSummary(name, provider ? "Food provider" : "Recipient", marksOf(user), counters, PlatformRules.WINDOW_DAYS);
    }

    /** The record (newest 50 events) for the admin's marks page. */
    @Transactional(readOnly = true)
    public List<MarkEventView> history(Long userId) {
        return markEventRepository.findTop50ByUser_UserIdOrderByCreatedAtDescMarkEventIdDesc(userId).stream()
                .map(e -> new MarkEventView(e.getCreatedAt().format(DATE_TIME), e.getType().getLabel(), e.isMarkGiven(),
                        e.getType() == MarkEventType.ADMIN_REMOVED ? "+1 (mark removed)" : (e.isMarkGiven() ? "-1 mark" : "free"),
                        e.getNote(), e.getClaim() == null ? null : e.getClaim().getClaimId(),
                        e.getAdmin() == null ? null : e.getAdmin().getFullName()))
                .toList();
    }

    /**
     * The PUBLIC profile number: missed pickup confirmations (both kinds) that COST a mark in the last 30 days.
     * The free ones are never counted here; they stay private on My profile.
     * An administrator's mark removal (e.g. after a dispute) is subtracted, so a cleared mark leaves the public
     * count too. A removal is not tied to one event, so any removal in the window counts (never below 0).
     */
    @Transactional(readOnly = true)
    public long penalizedMissedConfirmations(Long userId) {
        LocalDateTime since = LocalDateTime.now().minusDays(PlatformRules.WINDOW_DAYS);
        long penalized = Arrays.stream(MarkEventType.values())
                .filter(t -> t.countedAs() == MarkEventType.MISSED_CONFIRMATION)
                .mapToLong(t -> markEventRepository.countByUser_UserIdAndTypeAndMarkGivenTrueAndCreatedAtAfter(userId, t, since))
                .sum();
        long removed = markEventRepository.countByUser_UserIdAndTypeAndCreatedAtAfter(userId, MarkEventType.ADMIN_REMOVED, since);
        return Math.max(0, penalized - removed);
    }

    /** Is this user a provider or recipient (the only accounts with marks)? For the profile page. */
    @Transactional(readOnly = true)
    public boolean hasMarks(Long userId) {
        User u = userRepository.findById(userId).map(NegativeMarkService::real).orElse(null);
        return u instanceof Member;
    }

    // ---------- helpers ----------

    /** This user's events in the last 30 days that belong to the same counter as {@code type}. */
    private long countInWindow(Long userId, MarkEventType type, LocalDateTime now) {
        LocalDateTime since = now.minusDays(PlatformRules.WINDOW_DAYS);
        return Arrays.stream(MarkEventType.values())
                .filter(t -> t.countedAs() == type.countedAs())
                .mapToLong(t -> markEventRepository.countByUser_UserIdAndTypeAndCreatedAtAfter(userId, t, since))
                .sum();
    }

    /**
     * The REAL object behind a Hibernate "proxy". A link typed as User (e.g. Dispute.otherParty) is loaded lazily as
     * a stand-in that only knows it is a User, so "instanceof FoodProvider" would wrongly say no. unproxy() asks
     * Hibernate for the actual FoodProvider / RecipientOrganization object.
     */
    static User real(User user) {
        return (User) Hibernate.unproxy(user);
    }

    private User findMarkable(Long userId) {
        User user = real(userRepository.findById(userId).orElseThrow(() -> new BusinessRuleException("Account not found")));
        if (!(user instanceof Member)) {
            throw new BusinessRuleException("Only food providers and recipients have negative marks");
        }
        return user;
    }

    // The mark count lives ONCE in Member (shared by providers and recipients), so no "if provider ... else ...".
    // Callers have already checked the user is a provider or recipient (record / findMarkable).
    private static int marksOf(User user) {
        return ((Member) user).getNegativeMarkCount();
    }

    private static void setMarks(User user, int marks) {
        ((Member) user).setNegativeMarkCount(marks);
    }
}
