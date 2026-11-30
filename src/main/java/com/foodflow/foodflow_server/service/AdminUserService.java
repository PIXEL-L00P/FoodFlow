package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.UserAccountView;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.Member;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.Role;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Administrators manage user accounts.
 *
 * Only providers and recipients are managed here (administrators are managed by the owner).
 * An administrator can:
 *   - SUSPEND an active account, with a reason they MUST write (shown to the user at login)
 *   - make a suspended (or rejected) account ACTIVE again
 * Accounts still waiting for review are decided on the "Flagged accounts" page instead.
 * Who changed the status and when is recorded (reviewedByAdmin, reviewedAt).
 */
@Service
public class AdminUserService {

    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    private final UserRepository userRepository;
    private final AdministratorRepository administratorRepository;
    private final NotificationService notificationService;

    public AdminUserService(UserRepository userRepository, AdministratorRepository administratorRepository,
                            NotificationService notificationService) {
        this.userRepository = userRepository;
        this.administratorRepository = administratorRepository;
        this.notificationService = notificationService;
    }

    /**
     * All providers and recipients, newest first, optionally filtered.
     * @param role   FOOD_PROVIDER / RECIPIENT_ORGANIZATION, or null for both
     * @param status a status, or null for all
     */
    @Transactional(readOnly = true)
    public List<UserAccountView> listUsers(Role role, AccountStatus status) {
        return userRepository.findAll().stream()
                .filter(u -> !(u instanceof Administrator))
                .filter(u -> role == null || Role.of(u) == role)
                .filter(u -> status == null || u.getAccountStatus() == status)
                .sorted(Comparator.comparing(User::getCreatedAt).reversed())
                .map(this::toView)
                .toList();
    }

    /** Suspends an ACTIVE provider/recipient. The reason is required and shown to them at login. */
    @Transactional
    public void suspend(Long adminId, Long userId, String reason) {
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Please write the reason for suspending this account");
        }
        if (reason.trim().length() > 500) {
            throw new BusinessRuleException("Please keep the reason under 500 characters");
        }
        User user = findManagedUser(userId);
        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new BusinessRuleException("Only active accounts can be suspended");
        }
        user.setAccountStatus(AccountStatus.SUSPENDED);
        user.setStatusReason(reason.trim());
        user.markReviewed(findAdmin(adminId), LocalDateTime.now());
        // Kept as a record; the user is logged out at once and sees the reason on the login page.
        notificationService.notify(user, "Your account was suspended by an administrator. Reason: " + reason.trim());
    }

    /** Makes a SUSPENDED or REJECTED account ACTIVE again. */
    @Transactional
    public void activate(Long adminId, Long userId) {
        User user = findManagedUser(userId);
        if (user.getAccountStatus() == AccountStatus.PENDING_REVIEW) {
            throw new BusinessRuleException("This account is waiting for review; please decide on the Flagged accounts page");
        }
        if (user.getAccountStatus() == AccountStatus.ACTIVE) {
            throw new BusinessRuleException("This account is already active");
        }
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setStatusReason(null);
        user.markReviewed(findAdmin(adminId), LocalDateTime.now());
        notificationService.notify(user, "Your account is active again. You can use FoodFlow as before.");
    }

    // ---------- helpers ----------

    private User findManagedUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("Account not found"));
        if (user instanceof Administrator) {
            throw new BusinessRuleException("Administrators are managed by the supreme admin on the Administrators page");
        }
        return user;
    }

    private Administrator findAdmin(Long adminId) {
        return administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));
    }

    private UserAccountView toView(User u) {
        String roleLabel, typeLabel, name;
        int marks;
        if (u instanceof FoodProvider p) {
            roleLabel = "Food provider";
            typeLabel = p.getProviderType().getLabel();
        } else {
            RecipientOrganization r = (RecipientOrganization) u;
            roleLabel = "Recipient";
            typeLabel = r.getOrganizationType().getLabel();
        }
        // Both sides are a Member, so the name and the marks come from the shared class / ClaimParty.
        Member m = (Member) u;
        name = m.getDisplayName();
        marks = m.getNegativeMarkCount();
        String lastLogin = u.getLastLoginAt() == null ? "Never" : u.getLastLoginAt().format(DATE_TIME);
        return new UserAccountView(u.getUserId(), name, u.getFullName(), u.getEmail(), u.getPhone(),
                roleLabel, typeLabel, u.getAccountStatus().name(), u.getAccountStatus().getLabel(),
                u.getStatusReason(), lastLogin, ActivityLabel.of(u.getLastLoginAt()), u.getCreatedAt().format(DATE),
                marks);
    }
}
