package com.foodflow.foodflow_server.service;

import com.foodflow.foodflow_server.dto.VerificationDetails;
import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.FoodProvider;
import com.foodflow.foodflow_server.model.OrganizationType;
import com.foodflow.foodflow_server.model.ProviderType;
import com.foodflow.foodflow_server.model.RecipientOrganization;
import com.foodflow.foodflow_server.model.User;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

/**
 * HYBRID ACCOUNT VERIFICATION: the automatic part.
 *
 * What the system can honestly check: the FORMAT of a license / registration / NID number.
 * It cannot ask the government whether the number is real (that needs official database access,
 * which a real company would get by agreement). So:
 *   - valid number format            -> ACTIVE at once, no administrator involved
 *   - invalid number format          -> the form shows an error and NO account is created
 *   - no number (volunteers, events without a license, "other", community groups)
 *                                    -> PENDING_REVIEW: an administrator checks the details and document
 *
 * Two jobs, used in this order:
 *   1. findProviderProblems / findRecipientProblems: which required fields are missing or wrong
 *      for this account type. Each problem is "field name -> message", shown next to that input.
 *   2. runAutomaticChecks: once the form is complete, decide ACTIVE or PENDING_REVIEW (+ the reason).
 */
@Service
public class AccountVerificationService {

    /** The key used for a problem with the uploaded file (it is not a normal text field). */
    public static final String DOCUMENT = "document";

    // A license or registration number: 5 to 30 characters, only letters, digits, '-' and '/'.
    // e.g. "TL-2024/0098" is valid, "12" or "abc#$" are not.
    private static final Pattern NUMBER_FORMAT = Pattern.compile("^[A-Za-z0-9/-]{5,30}$");

    // A Bangladeshi NID number: digits only, 10 digits (smart card) or 13 / 17 digits (older cards).
    private static final Pattern NID_FORMAT = Pattern.compile("^(\\d{10}|\\d{13}|\\d{17})$");

    public static boolean isValidNumberFormat(String number) {
        return number != null && NUMBER_FORMAT.matcher(number.trim()).matches();
    }

    public static boolean isValidNid(String nid) {
        return nid != null && NID_FORMAT.matcher(nid.trim()).matches();
    }

    // ---------------------------------------------------------------------------------------
    // 1. Required fields per account type
    // ---------------------------------------------------------------------------------------

    /**
     * @param hasDocument true if the user attached a file
     * @return field -> message for everything missing or wrong (empty map = all good)
     */
    public Map<String, String> findProviderProblems(ProviderType type, String licenseNumber,
                                                    VerificationDetails d, boolean hasDocument) {
        Map<String, String> problems = new LinkedHashMap<>(); // keeps the order of the form
        if (type == null) {
            return problems; // the form itself already says "Please choose a provider type"
        }
        switch (type) {
            case RESTAURANT_HOTEL_CAFE, CATERING_SERVICE ->
                    requireValidNumber(problems, "licenseNumber", licenseNumber,
                            "Please enter your trade license number", "License number format is not valid");
            case EVENT_ORGANIZER -> {
                if (!isBlank(licenseNumber)) {
                    // A license was typed: it must be valid, then nothing else is needed.
                    checkNumberFormat(problems, "licenseNumber", licenseNumber, "License number format is not valid");
                } else {
                    // No license: the administrator needs the event details and a proof document.
                    require(problems, "eventName", d.eventName(), "Please enter the event name, or your license number");
                    if (d.eventDate() == null) {
                        problems.put("eventDate", "Please enter the event date");
                    }
                    require(problems, "eventVenue", d.eventVenue(), "Please enter the venue");
                    if (!hasDocument) {
                        problems.put(DOCUMENT, "Without a license, please upload a booking receipt, invitation or venue letter");
                    }
                }
            }
            case VOLUNTEER -> requireVolunteerDetails(problems, d);
            case OTHER -> {
                require(problems, "description", d.description(), "Please describe what you do");
                if (!hasDocument) {
                    problems.put(DOCUMENT, "Please upload a document that supports your description");
                }
            }
        }
        return problems;
    }

    public Map<String, String> findRecipientProblems(OrganizationType type, String registrationNumber,
                                                     VerificationDetails d, boolean hasDocument) {
        Map<String, String> problems = new LinkedHashMap<>();
        if (type == null) {
            return problems;
        }
        switch (type) {
            case NGO -> requireValidNumber(problems, "registrationNumber", registrationNumber,
                    "Please enter your NGO registration number", "Registration number format is not valid");
            case COMMUNITY_ORGANIZATION, OTHER -> {
                if (!isBlank(registrationNumber)) {
                    checkNumberFormat(problems, "registrationNumber", registrationNumber,
                            "Registration number format is not valid");
                } else {
                    require(problems, "description", d.description(),
                            "Please describe your organization, or enter a registration number");
                    if (!hasDocument) {
                        problems.put(DOCUMENT, "Without a registration number, please upload a supporting document "
                                + "(e.g. a letter from the ward councillor or Union Parishad)");
                    }
                }
            }
            case VOLUNTEER -> requireVolunteerDetails(problems, d);
        }
        return problems;
    }

    /** Volunteers (provider or recipient): NID + reference contact + what they do. Document optional. */
    private void requireVolunteerDetails(Map<String, String> problems, VerificationDetails d) {
        if (isBlank(d.nidNumber())) {
            problems.put("nidNumber", "Please enter your NID number");
        } else if (!isValidNid(d.nidNumber())) {
            problems.put("nidNumber", "Please enter a valid NID number (10, 13 or 17 digits)");
        }
        require(problems, "referenceName", d.referenceName(), "Please enter a reference person or NGO");
        require(problems, "referencePhone", d.referencePhone(), "Please enter the reference's phone number");
        require(problems, "description", d.description(), "Please describe what you do as a volunteer");
    }

    // ---------------------------------------------------------------------------------------
    // 2. The automatic decision (called by AuthService just before saving a new account)
    // ---------------------------------------------------------------------------------------

    /** Sets the new account's status and reason. Called BEFORE the account is saved. */
    public void runAutomaticChecks(User newUser) {
        if (newUser instanceof FoodProvider provider) {
            ProviderType type = provider.getProviderType();
            decide(newUser, isValidNumberFormat(provider.getLicenseNumber()),
                    type == ProviderType.VOLUNTEER || type == ProviderType.OTHER, reviewReason(type));
        } else if (newUser instanceof RecipientOrganization recipient) {
            OrganizationType type = recipient.getOrganizationType();
            decide(newUser, isValidNumberFormat(recipient.getRegistrationNumber()),
                    type == OrganizationType.VOLUNTEER, reviewReason(type));
        } else {
            // Administrators are created by /setup or by the owner, never through registration.
            newUser.setAccountStatus(AccountStatus.PENDING_REVIEW);
            newUser.setStatusReason("Unknown account type");
        }
    }

    /**
     * @param alwaysReview true for types that never have a license (volunteers, "other" providers):
     *                     they are reviewed even if they happen to type a number
     */
    private void decide(User user, boolean hasValidNumber, boolean alwaysReview, String reasonIfReview) {
        if (hasValidNumber && !alwaysReview) {
            user.setAccountStatus(AccountStatus.ACTIVE);
            user.setStatusReason(null);
        } else {
            user.setAccountStatus(AccountStatus.PENDING_REVIEW);
            user.setStatusReason(reasonIfReview);
        }
    }

    private String reviewReason(ProviderType type) {
        return switch (type) {
            case VOLUNTEER -> "Volunteer account: NID and reference need to be checked by an administrator";
            case EVENT_ORGANIZER -> "No license: the event details and document need to be checked by an administrator";
            case OTHER -> "The description and document need to be checked by an administrator";
            default -> "The license number needs to be checked by an administrator";
        };
    }

    private String reviewReason(OrganizationType type) {
        return switch (type) {
            case VOLUNTEER -> "Volunteer account: NID and reference need to be checked by an administrator";
            case NGO -> "The registration number needs to be checked by an administrator";
            default -> "No registration number: the description and document need to be checked by an administrator";
        };
    }

    // ---------------------------------------------------------------------------------------
    // Small helpers
    // ---------------------------------------------------------------------------------------

    private static void requireValidNumber(Map<String, String> problems, String field, String value,
                                           String missingMessage, String invalidMessage) {
        if (isBlank(value)) {
            problems.put(field, missingMessage);
        } else {
            checkNumberFormat(problems, field, value, invalidMessage);
        }
    }

    private static void checkNumberFormat(Map<String, String> problems, String field, String value, String message) {
        if (!isValidNumberFormat(value)) {
            problems.put(field, message + " (5 to 30 letters, digits, - or /)");
        }
    }

    private static void require(Map<String, String> problems, String field, String value, String message) {
        if (isBlank(value)) {
            problems.put(field, message);
        }
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
