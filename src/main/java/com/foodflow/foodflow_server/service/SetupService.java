package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.SetupForm;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.AdminRole;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.repository.AdministratorRepository;
import com.foodflow.foodflow_server.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * First-run setup: creates the OWNER (the first administrator).
 *
 * Rule: the setup page works ONLY while no administrator exists. After the owner
 * is created it is locked forever; further admins are added by the owner. That is how
 * a real system is handed over: the client opens the empty site, creates their own owner
 * account, and nobody ever types an admin into the database by hand.
 */
@Service
public class SetupService {

    private final AdministratorRepository administratorRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public SetupService(AdministratorRepository administratorRepository, UserRepository userRepository,
                        PasswordEncoder passwordEncoder) {
        this.administratorRepository = administratorRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** True once any administrator exists: the setup page is then locked. */
    @Transactional(readOnly = true)
    public boolean isSetupComplete() {
        return administratorRepository.count() > 0;
    }

    /**
     * Creates the owner account.
     * The lock is checked AGAIN here (not only when the page is shown), because someone could
     * send the form directly without opening the page. The server must never trust the page alone.
     */
    @Transactional
    public void createOwner(SetupForm form) {
        if (isSetupComplete()) {
            throw new BusinessRuleException("Setup is already complete. The supreme admin account exists.");
        }

        String email = AuthService.normalizeEmail(form.getEmail());
        if (userRepository.existsByEmail(email)) {
            throw new BusinessRuleException("This email is already registered");
        }

        Administrator owner = new Administrator(
                form.getFullName().trim(), email, passwordEncoder.encode(form.getPassword()),
                form.getPhone().trim(), form.getAddress().trim(),
                AdminRole.OWNER,
                null);                       // nobody created the owner: it comes from this page

        // The owner is trusted from the start: no automatic check, no review.
        owner.setAccountStatus(AccountStatus.ACTIVE);

        administratorRepository.save(owner); // INSERT INTO users ... + INSERT INTO administrator ...
    }
}
