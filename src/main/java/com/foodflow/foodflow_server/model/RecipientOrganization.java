package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/**
 * A recipient organization (NGO, charity, shelter, community organization).
 * Recipients search AVAILABLE donations, claim them, collect the food and prove distribution.
 *
 * Stored like FoodProvider: User fields in "users"; the Member fields and the extra fields below in
 * "recipient_organization", linked by the same id number (here named "organization_id").
 */
@Entity
@Table(name = "recipient_organization")
@PrimaryKeyJoinColumn(name = "organization_id")
public class RecipientOrganization extends Member {

    @Column(nullable = false, length = 150)
    private String organizationName;

    // One field instead of one subclass per recipient kind (see OrganizationType).
    // Stored as the word in a VARCHAR column (see the comment on accountStatus in User for why).
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private OrganizationType organizationType;

    // Official government registration number of the NGO/charity.
    // The automatic account check looks at it. Not forced NOT NULL here, so the
    // service decides what happens when it's missing (like the provider's license number).
    @Column(length = 50)
    private String registrationNumber;

    // Goes UP when an admin verifies this recipient's distribution proof.
    // A primitive int starts at 0, and Hibernate makes the column NOT NULL.
    @Column(nullable = false)
    private int reputationScore = 0;

    // (negativeMarkCount is in Member now: providers and recipients share it. getNegativeMarkCount() and
    //  setNegativeMarkCount() still work on a RecipientOrganization, inherited from Member.)

    /** For JPA only (see the comment in User). */
    protected RecipientOrganization() {
    }

    public RecipientOrganization(String fullName, String email, String passwordHash, String phone, String address,
                                 String organizationName, OrganizationType organizationType,
                                 String registrationNumber) {
        super(fullName, email, passwordHash, phone, address);
        this.organizationName = organizationName;
        this.organizationType = organizationType;
        this.registrationNumber = registrationNumber;
    }

    /** Same number as getUserId(), with a role-specific name. */
    public Long getOrganizationId() {
        return getUserId();
    }

    public String getOrganizationName() {
        return organizationName;
    }

    public void setOrganizationName(String organizationName) {
        this.organizationName = organizationName;
    }

    public OrganizationType getOrganizationType() {
        return organizationType;
    }

    public void setOrganizationType(OrganizationType organizationType) {
        this.organizationType = organizationType;
    }

    public String getRegistrationNumber() {
        return registrationNumber;
    }

    public void setRegistrationNumber(String registrationNumber) {
        this.registrationNumber = registrationNumber;
    }

    public int getReputationScore() {
        return reputationScore;
    }

    public void setReputationScore(int reputationScore) {
        this.reputationScore = reputationScore;
    }

    // ---------- ClaimParty: how a RECIPIENT answers (see the interface) ----------

    @Override
    public String getDisplayName() { return organizationName; }

    @Override
    public String getRoleLabel() { return "Recipient organization"; }

    @Override
    public String getCategoryLabel() { return organizationType.getLabel(); }
}
