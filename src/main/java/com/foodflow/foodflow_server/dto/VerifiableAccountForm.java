package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Account form fields used by BOTH providers and recipients for verification.
 * They are optional here because which ones are REQUIRED depends on the account type;
 * AccountVerificationService decides that and its messages appear next to these inputs.
 * The annotations below only check the shape of what was typed.
 */
public class VerifiableAccountForm extends AccountForm {

    // Only digits; the exact length rule (10, 13 or 17) is in AccountVerificationService.
    @Pattern(regexp = "^$|^[0-9]+$", message = "The NID number may contain digits only")
    private String nidNumber;

    @Size(max = 100, message = "Name must be at most 100 characters")
    private String referenceName;

    @Pattern(regexp = "^$|^[0-9+\\- ]{6,30}$", message = "Use digits, spaces, + or - only (6 to 30 characters)")
    private String referencePhone;

    @Size(max = 500, message = "Please keep it under 500 characters")
    private String description;

    /*
     * The REQUIRED "I have read and agree to the platform rules" tick box (business rule "Platform rules page").
     * A tick box that is NOT ticked sends nothing at all; Thymeleaf's th:field adds a hidden marker so Spring
     * then sets false. @AssertTrue = only true is accepted, so an unticked box shows the message and no account
     * is created. (A plain boolean, not Boolean: @AssertTrue would let a null through.)
     * Here (not in AccountForm) because only the public register forms need it, not the supreme admin's setup.
     */
    @AssertTrue(message = "Please read and accept the platform rules")
    private boolean agreedToRules;

    public String getNidNumber() { return nidNumber; }
    public void setNidNumber(String nidNumber) { this.nidNumber = nidNumber; }

    public String getReferenceName() { return referenceName; }
    public void setReferenceName(String referenceName) { this.referenceName = referenceName; }

    public String getReferencePhone() { return referencePhone; }
    public void setReferencePhone(String referencePhone) { this.referencePhone = referencePhone; }

    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }

    public boolean isAgreedToRules() { return agreedToRules; }
    public void setAgreedToRules(boolean agreedToRules) { this.agreedToRules = agreedToRules; }
}
