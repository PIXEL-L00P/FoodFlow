package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.ActivityLabel;
import com.foodflow.foodflow_server.dto.ProfileForm;
import com.foodflow.foodflow_server.dto.ProfileInfo;
import com.foodflow.foodflow_server.model.AdminRole;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.ClaimParty;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.Member;
import com.foodflow.foodflow_server.model.OrganizationType;
import com.foodflow.foodflow_server.model.ProviderType;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.User;
import com.foodflow.foodflow_server.repository.UserRepository;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * "Manage profile": every user can see their account and change their own details.
 * The password is changed on its own page (/change-password, AuthService.changePassword).
 */
@Service
public class ProfileService {

    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH);

    private final UserRepository userRepository;

    public ProfileService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** The read-only facts shown on the profile page. */
    @Transactional(readOnly = true)
    public ProfileInfo getInfo(Long userId) {
        User u = find(userId);
        String typeLabel, organizationLabel, numberLabel = null, number = null;
        if (u instanceof FoodProvider p) {
            typeLabel = p.getProviderType().getLabel();
            organizationLabel = p.getProviderType() == ProviderType.VOLUNTEER
                    ? "Your name or volunteer group name" : "Business or organization name";
            if (p.getLicenseNumber() != null) {
                numberLabel = "Trade license number";
                number = p.getLicenseNumber();
            }
        } else if (u instanceof RecipientOrganization r) {
            typeLabel = r.getOrganizationType().getLabel();
            organizationLabel = r.getOrganizationType() == OrganizationType.VOLUNTEER
                    ? "Your name or volunteer group name" : "Organization name";
            if (r.getRegistrationNumber() != null) {
                numberLabel = "Registration number";
                number = r.getRegistrationNumber();
            }
        } else {
            Administrator a = (Administrator) u;
            typeLabel = a.getAdminRole().getLabel();
            organizationLabel = null; // administrators have no organization name
        }
        // ClaimParty: a provider and a recipient each say their own role label.
        String roleLabel = u instanceof ClaimParty party ? party.getRoleLabel() : "Administrator";
        String lastLogin = u.getLastLoginAt() == null ? "Never" : u.getLastLoginAt().format(DATE_TIME);
        return new ProfileInfo(u.getEmail(), roleLabel, typeLabel, u.getAccountStatus().getLabel(),
                u.getCreatedAt().format(DATE), lastLogin, ActivityLabel.of(u.getLastLoginAt()),
                organizationLabel, numberLabel, number);
    }

    /** The edit form, filled with the current values. */
    @Transactional(readOnly = true)
    public ProfileForm getForm(Long userId) {
        User u = find(userId);
        ProfileForm form = new ProfileForm();
        form.setFullName(u.getFullName());
        form.setPhone(u.getPhone());
        form.setAddress(u.getAddress());
        if (u instanceof Member m) { // administrators have no public profile, so no contact choices
            form.setShowNameOnProfile(m.isShowNameOnProfile());
            form.setShowPhoneOnProfile(m.isShowPhoneOnProfile());
            form.setShowEmailOnProfile(m.isShowEmailOnProfile());
        }
        if (u instanceof FoodProvider p) {
            form.setOrganizationName(p.getBusinessName());
        } else if (u instanceof RecipientOrganization r) {
            form.setOrganizationName(r.getOrganizationName());
        }
        return form;
    }

    /**
     * Fields that are required for this user but empty: field -> message (shown next to the input).
     * Address and organization name are required for providers and recipients, not for administrators.
     */
    @Transactional(readOnly = true)
    public Map<String, String> findProblems(Long userId, ProfileForm form) {
        Map<String, String> problems = new LinkedHashMap<>();
        User u = find(userId);
        if (!(u instanceof Administrator)) {
            if (isBlank(form.getAddress())) {
                problems.put("address", "Please enter your address");
            }
            if (isBlank(form.getOrganizationName())) {
                problems.put("organizationName", "Please enter a name");
            }
        }
        return problems;
    }

    /** Saves the changes. @return the (possibly new) full name, for the session. */
    @Transactional
    public String update(Long userId, ProfileForm form) {
        if (!findProblems(userId, form).isEmpty()) {
            throw new BusinessRuleException("Please fill in all required fields");
        }
        User u = find(userId);
        u.setFullName(form.getFullName().trim());
        u.setPhone(form.getPhone().trim());
        u.setAddress(isBlank(form.getAddress()) ? null : form.getAddress().trim());
        if (u instanceof Member m) {
            // admins have no public profile, so only providers and recipients (Member) save these choices
            m.setShowNameOnProfile(form.isShowNameOnProfile());
            m.setShowPhoneOnProfile(form.isShowPhoneOnProfile());
            m.setShowEmailOnProfile(form.isShowEmailOnProfile());
        }
        if (u instanceof FoodProvider p) {
            p.setBusinessName(form.getOrganizationName().trim());
        } else if (u instanceof RecipientOrganization r) {
            r.setOrganizationName(form.getOrganizationName().trim());
        }
        return u.getFullName();
    }

    private User find(Long userId) {
        return userRepository.findById(userId).orElseThrow(() -> new BusinessRuleException("Account not found"));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
