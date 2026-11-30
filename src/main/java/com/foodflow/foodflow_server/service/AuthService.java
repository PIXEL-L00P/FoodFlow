package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.LoginRequest;
import com.foodflow.foodflow_server.dto.RegisterRequest;
import com.foodflow.foodflow_server.dto.StoredDocument;
import com.foodflow.foodflow_server.dto.VerificationDetails;
import com.foodflow.foodflow_server.dto.UserResponse;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.Member;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;
import java.util.Map;

/**
 * Business rules for registering and logging in.
 *
 * Layers: page controller -> AuthService (rules, HERE)
 * -> UserRepository (database).
 */
@Service
public class AuthService {

    private final UserRepository userRepository;
    private final AccountVerificationService accountVerificationService;

    // BCrypt: a one-way password hash with a random "salt" mixed in, so two users with the
    // same password still get different hashes, and the hash can't be turned back into the
    // password. It is deliberately slow, which makes guessing millions of passwords impractical.
    // The encoder object itself comes from config/PasswordConfig (shared by every service).
    private final PasswordEncoder passwordEncoder;
    private final NotificationService notificationService;

    /**
     * DEPENDENCY INJECTION: we don't create the repository, the verification service or the
     * encoder ourselves. Spring sees this constructor, finds the objects it already created at
     * startup, and passes them in. So every class shares the same ones.
     */
    public AuthService(UserRepository userRepository, AccountVerificationService accountVerificationService,
                       PasswordEncoder passwordEncoder, NotificationService notificationService) {
        this.userRepository = userRepository;
        this.accountVerificationService = accountVerificationService;
        this.passwordEncoder = passwordEncoder;
        this.notificationService = notificationService;
    }

    /**
     * register -> validateRegistrationDetails -> createUserAccount -> registrationSuccessful
     *                                                 or showRegistrationError.
     *
     * @Transactional = everything inside runs as ONE database transaction. Saving a provider
     * writes 2 rows (users + food_provider); if anything fails half-way, BOTH are undone, so
     * we never get half an account.
     */
    @Transactional
    public UserResponse register(RegisterRequest request, VerificationDetails details, StoredDocument document) {
        // Store emails in one form, so "Ali@Mail.com " and "ali@mail.com" are the same account.
        String email = normalizeEmail(request.email());

        // validateRegistrationDetails(): the email must be unused.
        if (userRepository.existsByEmail(email)) {
            throw new BusinessRuleException("This email is already registered");
        }

        // Check the type-specific requirements AGAIN here, not only on the page:
        // the server never trusts that the page did its job (a form can be sent directly).
        boolean hasDocument = document != null;
        Map<String, String> problems = switch (request.role()) {
            case FOOD_PROVIDER -> accountVerificationService.findProviderProblems(
                    request.providerType(), request.licenseNumber(), details, hasDocument);
            case RECIPIENT_ORGANIZATION -> accountVerificationService.findRecipientProblems(
                    request.organizationType(), request.registrationNumber(), details, hasDocument);
            case ADMINISTRATOR -> Map.of();
        };
        if (!problems.isEmpty()) {
            throw new BusinessRuleException(problems.values().iterator().next());
        }

        // Hash the password NOW; the plain password is never stored anywhere.
        String passwordHash = passwordEncoder.encode(request.password());

        // createUserAccount(): build the right subclass for the chosen role.
        // Member: only providers and recipients register, and the verification details below belong to Member.
        Member newUser = switch (request.role()) {
            case FOOD_PROVIDER -> createFoodProvider(request, email, passwordHash);
            case RECIPIENT_ORGANIZATION -> createRecipientOrganization(request, email, passwordHash);
            // Admins handle flagged items; they must not be able to sign themselves up.
            case ADMINISTRATOR -> throw new BusinessRuleException("Administrators cannot register themselves");
        };

        // The verification details and the uploaded document, for the administrator.
        newUser.setNidNumber(trimOrNull(details.nidNumber()));
        newUser.setReferenceName(trimOrNull(details.referenceName()));
        newUser.setReferencePhone(trimOrNull(details.referencePhone()));
        newUser.setVerificationNote(trimOrNull(details.description()));
        if (newUser instanceof FoodProvider provider && !isBlank(details.eventName())) {
            provider.setEvent(details.eventName().trim(), details.eventDate(), trimOrNull(details.eventVenue()));
        }
        if (hasDocument) {
            newUser.setDocument(document.path(), document.originalName());
        }

        // The register forms only reach this point when "I agree to the platform rules" was ticked
        // (@AssertTrue on VerifiableAccountForm), so record WHEN they agreed.
        newUser.acceptRules(LocalDateTime.now());

        // Hybrid verification: the system decides ACTIVE or PENDING_REVIEW (+ the reason).
        accountVerificationService.runAutomaticChecks(newUser);

        // save() -> Hibernate runs INSERT INTO users ... and INSERT INTO food_provider/recipient_organization ...
        User saved = userRepository.save(newUser);
        // Business rule "Notifications": the account result (the first message in their notifications).
        notificationService.notify(saved, saved.getAccountStatus() == AccountStatus.ACTIVE
                ? "Welcome to FoodFlow! Your details passed the automatic check, so your account is active."
                : "Thank you for registering. An administrator is checking your details: " + saved.getStatusReason());
        return UserResponse.from(saved);
    }

    /**
     * login -> authenticateUser -> loginSuccessful(role) or showLoginError.
     * Not read-only any more: a successful login also saves the login time (lastLoginAt).
     */
    @Transactional
    public UserResponse login(LoginRequest request) {
        String email = normalizeEmail(request.email());

        // Same message for "no such email" and "wrong password": telling them apart would let
        // a stranger find out which emails have accounts.
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new BusinessRuleException("Invalid email or password"));

        // matches() hashes the typed password with the salt stored inside the hash and compares.
        if (!passwordEncoder.matches(request.password(), user.getPasswordHash())) {
            throw new BusinessRuleException("Invalid email or password");
        }

        // Login succeeds only if the account is ACTIVE.
        if (user.getAccountStatus() == AccountStatus.PENDING_REVIEW) {
            throw new BusinessRuleException("Your account is waiting for administrator review");
        }
        // The fixed sentence comes from the system; the reason is what the administrator wrote.
        if (user.getAccountStatus() == AccountStatus.REJECTED) {
            throw new BusinessRuleException(refusalMessage("Your registration was not approved.", user.getStatusReason()));
        }
        if (user.getAccountStatus() == AccountStatus.SUSPENDED) {
            throw new BusinessRuleException(refusalMessage("Your account has been suspended.", user.getStatusReason()));
        }

        // Remember WHEN they logged in (for the activity labels). Only successful logins count.
        // No save(): inside @Transactional, Hibernate writes the change when the method ends.
        user.recordLogin(LocalDateTime.now());
        return UserResponse.from(user);
    }

    /**
     * Change password (Manage Profile / forced change at first login).
     * The CURRENT password must be correct, so someone who finds a logged-in computer can't
     * lock the owner out. The new password is stored only as a new BCrypt hash.
     */
    @Transactional
    public void changePassword(Long userId, String currentPassword, String newPassword) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new BusinessRuleException("Account not found"));

        if (!passwordEncoder.matches(currentPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("Your current password is not correct");
        }
        if (passwordEncoder.matches(newPassword, user.getPasswordHash())) {
            throw new BusinessRuleException("The new password must be different from the current one");
        }

        user.setPasswordHash(passwordEncoder.encode(newPassword));
        clearTemporaryPassword(user); // a temporary password is now replaced
        // No save() needed: inside @Transactional, Hibernate notices the changed fields of a loaded
        // entity and writes an UPDATE automatically when the method ends ("dirty checking").
    }

    // ---------- helpers (private: only this class uses them) ----------

    /**
     * Builds the login message for a refused account:
     *   "<what happened> Reason: <the administrator's words>. If you believe this is a mistake, ..."
     * If no reason was stored, the "Reason:" part is left out (instead of printing "null").
     */
    private static String refusalMessage(String whatHappened, String adminReason) {
        StringBuilder message = new StringBuilder(whatHappened);
        if (!isBlank(adminReason)) {
            String reason = adminReason.trim();
            message.append(" Reason: ").append(reason);
            if (!reason.endsWith(".") && !reason.endsWith("!") && !reason.endsWith("?")) {
                message.append('.');
            }
        }
        message.append(" If you believe this is a mistake, please contact the FoodFlow administrators.");
        return message.toString();
    }

    private FoodProvider createFoodProvider(RegisterRequest r, String email, String passwordHash) {
        if (isBlank(r.businessName())) {
            throw new BusinessRuleException("businessName is required for a food provider");
        }
        if (r.providerType() == null) {
            throw new BusinessRuleException("providerType is required for a food provider");
        }
        return new FoodProvider(r.fullName().trim(), email, passwordHash, trimOrNull(r.phone()),
                trimOrNull(r.address()), r.businessName().trim(), r.providerType(),
                trimOrNull(r.licenseNumber()));   // may be empty (volunteers, events without a license)
    }

    private RecipientOrganization createRecipientOrganization(RegisterRequest r, String email, String passwordHash) {
        if (isBlank(r.organizationName())) {
            throw new BusinessRuleException("organizationName is required for a recipient organization");
        }
        if (r.organizationType() == null) {
            throw new BusinessRuleException("organizationType is required for a recipient organization");
        }
        return new RecipientOrganization(r.fullName().trim(), email, passwordHash, trimOrNull(r.phone()),
                trimOrNull(r.address()), r.organizationName().trim(), r.organizationType(),
                trimOrNull(r.registrationNumber()));
    }

    /** Package-visible so SetupService stores emails exactly the same way. */
    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    /**
     * After a new password: an administrator no longer has the temporary one. Only administrators have this flag,
     * so for providers and recipients there is nothing to do. real() first, because a loaded link may be a
     * Hibernate "proxy" that would not say it is an Administrator.
     */
    private static void clearTemporaryPassword(User user) {
        if (NegativeMarkService.real(user) instanceof Administrator admin) {
            admin.setMustChangePassword(false);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    /** Empty text becomes NULL in the database, instead of an empty string. */
    private static String trimOrNull(String value) {
        return isBlank(value) ? null : value.trim();
    }
}
