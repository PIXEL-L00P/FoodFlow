package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.FlaggedAccountView;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.Member;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The administrator's review of FLAGGED accounts.
 *
 * The automatic check (AccountVerificationService) already activated every account with a valid
 * number. Only the rest arrives here as PENDING_REVIEW. An administrator looks at the details and
 * the uploaded document, then approves (ACTIVE) or rejects (REJECTED, reason required).
 * Who decided and when is recorded on the account (reviewedByAdmin, reviewedAt).
 */
@Service
public class AdminAccountService {

    /** The two choices of the Approve / Reject dropdown. */
    public enum Decision { APPROVE, REJECT }

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final UserRepository userRepository;
    private final AdministratorRepository administratorRepository;
    private final NotificationService notificationService;

    public AdminAccountService(UserRepository userRepository, AdministratorRepository administratorRepository,
                               NotificationService notificationService) {
        this.userRepository = userRepository;
        this.administratorRepository = administratorRepository;
        this.notificationService = notificationService;
    }

    /** For the admin dashboard: how many accounts are waiting. */
    @Transactional(readOnly = true)
    public long countPending() {
        return userRepository.countByAccountStatus(AccountStatus.PENDING_REVIEW);
    }

    /** The list page: every waiting account, the one waiting longest first. */
    @Transactional(readOnly = true)
    public List<FlaggedAccountView> listPending() {
        return userRepository.findByAccountStatusOrderByCreatedAtAsc(AccountStatus.PENDING_REVIEW)
                .stream().map(this::toView).toList();
    }

    /** One waiting account (the review page). */
    @Transactional(readOnly = true)
    public FlaggedAccountView getPending(Long userId) {
        return toView(findPending(userId));
    }

    /** Where the account's uploaded document is stored (for the document viewer). */
    @Transactional(readOnly = true)
    public StoredDocument findDocument(Long userId) {
        return userRepository.findById(userId)
                .map(NegativeMarkService::real)
                // only providers and recipients (Member) can have an uploaded document
                .filter(u -> u instanceof Member m && m.getDocumentPath() != null)
                .map(u -> (Member) u)
                .map(m -> new StoredDocument(m.getDocumentPath(), m.getDocumentOriginalName()))
                .orElseThrow(() -> new BusinessRuleException("This account has no document"));
    }

    /**
     * Approve or reject a flagged account.
     *
     * @param adminId  the logged-in administrator (from the session)
     * @param decision APPROVE -> ACTIVE (can log in); REJECT -> REJECTED (sees the reason at login)
     * @param reason   REQUIRED when rejecting; optional note when approving
     */
    @Transactional
    public void review(Long adminId, Long userId, Decision decision, String reason) {
        if (decision == null) {
            throw new BusinessRuleException("Please choose Approve or Reject");
        }
        String cleanReason = (reason == null || reason.isBlank()) ? null : reason.trim();
        if (decision == Decision.REJECT && cleanReason == null) {
            throw new BusinessRuleException("Please write the reason for rejecting this account");
        }
        if (cleanReason != null && cleanReason.length() > 500) {
            throw new BusinessRuleException("Please keep the reason under 500 characters");
        }

        User user = findPending(userId); // also stops a second decision on an already reviewed account
        Administrator admin = administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));

        if (decision == Decision.APPROVE) {
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setStatusReason(cleanReason); // usually empty; an optional note is kept
        } else {
            user.setAccountStatus(AccountStatus.REJECTED);
            user.setStatusReason(cleanReason); // shown to the user when they try to log in
        }
        user.markReviewed(admin, LocalDateTime.now());
        // Business rule "Notifications": the account result. A rejected user can't log in, but the record is
        // kept (and they already see the reason on the login page).
        notificationService.notify(user, decision == Decision.APPROVE
                ? "Welcome to FoodFlow! An administrator checked your details and approved your account."
                : "Your registration was not approved. Reason: " + cleanReason);
        // No save(): inside @Transactional, Hibernate writes the changed fields when the method ends.
    }

    // ---------- helpers ----------

    private User findPending(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("Account not found"));
        if (user.getAccountStatus() != AccountStatus.PENDING_REVIEW) {
            throw new BusinessRuleException("This account has already been reviewed");
        }
        return user;
    }

    /** Copies the entity into the display record (inside the transaction, so lazy fields can be read). */
    private FlaggedAccountView toView(User u) {
        String roleLabel, typeLabel, typeName, name, number, numberLabel;
        String eventName = null, eventDate = null, eventVenue = null;

        if (u instanceof FoodProvider p) {
            roleLabel = "Food provider";
            typeLabel = p.getProviderType().getLabel();
            typeName = p.getProviderType().name();
            name = p.getBusinessName();
            number = p.getLicenseNumber();
            numberLabel = "Trade license number";
            eventName = p.getEventName();
            eventDate = p.getEventDate() == null ? null : p.getEventDate().format(DATE);
            eventVenue = p.getEventVenue();
        } else if (u instanceof RecipientOrganization r) {
            roleLabel = "Recipient";
            typeLabel = r.getOrganizationType().getLabel();
            typeName = r.getOrganizationType().name();
            name = r.getOrganizationName();
            number = r.getRegistrationNumber();
            numberLabel = "Registration number";
        } else {
            roleLabel = "Administrator";
            typeLabel = typeName = "ADMINISTRATOR";
            name = u.getFullName();
            number = null;
            numberLabel = "";
        }

        // Verification details exist only on providers and recipients (Member); an administrator is never pending.
        Member m = u instanceof Member member ? member : null;
        long waitingHours = Duration.between(u.getCreatedAt(), LocalDateTime.now()).toHours();
        return new FlaggedAccountView(
                u.getUserId(), roleLabel, typeLabel, typeName, name, u.getFullName(), u.getEmail(),
                u.getPhone(), u.getAddress(), number, numberLabel,
                m == null ? null : m.getNidNumber(), m == null ? null : m.getReferenceName(),
                m == null ? null : m.getReferencePhone(), m == null ? null : m.getVerificationNote(),
                eventName, eventDate, eventVenue,
                m != null && m.getDocumentPath() != null, m == null ? null : m.getDocumentOriginalName(),
                u.getStatusReason(), u.getCreatedAt().format(DATE_TIME), waitingHours);
    }
}
