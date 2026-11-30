package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.AdminView;
import com.foodflow.foodflow_server.dto.NewAdminForm;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.AdminRole;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The OWNER manages the other administrators:
 *   - add an administrator with a temporary password (they must change it at first login)
 *   - deactivate an administrator (SUSPENDED: can't log in) and reactivate them later
 * Only the OWNER may do this (AccessInterceptor protects /admin/admins/**, and this service checks
 * again, because the server never trusts the page alone). The owner can never be deactivated.
 */
@Service
public class AdminManagementService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    private final AdministratorRepository administratorRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    public AdminManagementService(AdministratorRepository administratorRepository, UserRepository userRepository,
                                  PasswordEncoder passwordEncoder, NotificationService notificationService) {
        this.administratorRepository = administratorRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

    /** All administrators: the owner first, then the others by name. */
    @Transactional(readOnly = true)
    public List<AdminView> listAdmins() {
        return administratorRepository.findAll().stream()
                .sorted(Comparator.comparing((Administrator a) -> a.getAdminRole() != AdminRole.OWNER)
                        .thenComparing(Administrator::getFullName, String.CASE_INSENSITIVE_ORDER))
                .map(this::toView)
                .toList();
    }

    /** Creates a new ADMIN, recorded as created by this owner. */
    @Transactional
    public void addAdmin(Long ownerId, NewAdminForm form) {
        Administrator owner = requireOwner(ownerId);

        String email = AuthService.normalizeEmail(form.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessRuleException("This email is already registered");
        }

        Administrator admin = new Administrator(
                form.getFullName().trim(), email, passwordEncoder.encode(form.getTemporaryPassword()),
                form.getPhone().trim(), null,
                AdminRole.ADMIN,
                owner);                                   // WHO created the admin
        admin.setAccountStatus(AccountStatus.ACTIVE);     // added by the owner: no verification needed
        admin.setMustChangePassword(true);                // temporary password -> forced change at first login
        administratorRepository.save(admin);              // "when" = createdAt, set automatically
        notificationService.notify(admin, "Welcome to FoodFlow! " + owner.getFullName()
                + " added you as an administrator.");
    }

    /**
     * Deactivated admins can't log in (status SUSPENDED). The owner MUST write the reason;
     * the admin sees it at login inside the system's message.
     */
    @Transactional
    public void deactivate(Long ownerId, Long adminId, String reason) {
        requireOwner(ownerId);
        if (reason == null || reason.isBlank()) {
            throw new BusinessRuleException("Please write the reason for deactivating this administrator");
        }
        if (reason.trim().length() > 500) {
            throw new BusinessRuleException("Please keep the reason under 500 characters");
        }
        Administrator admin = findAdmin(adminId);
        if (admin.getAdminRole() == AdminRole.OWNER) {
            throw new BusinessRuleException("The supreme admin account can't be deactivated");
        }
        admin.setAccountStatus(AccountStatus.SUSPENDED);
        admin.setStatusReason(reason.trim());
    }

    @Transactional
    public void reactivate(Long ownerId, Long adminId) {
        requireOwner(ownerId);
        Administrator admin = findAdmin(adminId);
        if (admin.getAdminRole() == AdminRole.OWNER) {
            throw new BusinessRuleException("The supreme admin account is always active");
        }
        admin.setAccountStatus(AccountStatus.ACTIVE);
        admin.setStatusReason(null);
    }

    // ---------- helpers ----------

    private Administrator requireOwner(Long ownerId) {
        Administrator owner = findAdmin(ownerId);
        if (owner.getAdminRole() != AdminRole.OWNER) {
            throw new BusinessRuleException("Only the supreme admin can manage administrators");
        }
        return owner;
    }

    private Administrator findAdmin(Long adminId) {
        return administratorRepository.findById(adminId)
                .orElseThrow(() -> new BusinessRuleException("Administrator not found"));
    }

    private AdminView toView(Administrator a) {
        boolean owner = a.getAdminRole() == AdminRole.OWNER;
        String createdBy = a.getCreatedBy() == null ? "First-time setup" : a.getCreatedBy().getFullName();
        String lastLogin = a.getLastLoginAt() == null ? "Never" : a.getLastLoginAt().format(DATE_TIME);
        return new AdminView(a.getAdminId(), a.getFullName(), a.getEmail(), a.getPhone(),
                a.getAdminRole().getLabel(), owner, a.getAccountStatus() == AccountStatus.ACTIVE,
                a.getStatusReason(), a.isMustChangePassword(), createdBy, a.getCreatedAt().format(DATE),
                lastLogin, ActivityLabel.of(a.getLastLoginAt()));
    }
}
