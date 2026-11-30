package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;

/**
 * A food provider (restaurant, hotel, cafe, caterer, event organizer, or a volunteer).
 * Providers post surplus food and approve or reject claims on it.
 *
 * "extends Member" -> a FoodProvider IS a Member (and so a User): it has every User field, every Member field
 * (verification details, profile choices, negative marks) and the ones below.
 * In the database (JOINED inheritance) the User fields are in "users"; the Member fields and the extra
 * fields below go into the "food_provider" table (Member is a @MappedSuperclass, it has no table).
 *
 * @PrimaryKeyJoinColumn(name = "provider_id") -> the key column of this table is called
 * "provider_id". Its VALUE is the same number as users.user_id (one person = one id), and it
 * is also a foreign key to users.user_id. We just give it a clear, role-specific name.
 */
@Entity
@Table(name = "food_provider")
@PrimaryKeyJoinColumn(name = "provider_id")
public class FoodProvider extends Member {

    // Name of the restaurant/hotel/company. A volunteer can enter their own or their group's name.
    @Column(nullable = false, length = 150)
    private String businessName;

    // One field instead of one subclass per provider kind (see ProviderType).
    // Stored as the word in a VARCHAR column (see the comment on accountStatus in User for why).
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 30)
    private ProviderType providerType;

    // Trade license / food business license number. Required for restaurants and caterers,
    // optional for event organizers, not asked from volunteers or "other" (see AccountVerificationService).
    // A valid FORMAT makes the account ACTIVE automatically; without one, an administrator reviews it.
    @Column(length = 50)
    private String licenseNumber;

    // Event organizers WITHOUT a license describe the event instead (plus an uploaded document),
    // so an administrator can check it. Empty for every other provider.
    @Column(length = 150)
    private String eventName;

    private LocalDate eventDate;

    @Column(length = 255)
    private String eventVenue;

    // (negativeMarkCount is in Member now: providers and recipients share it.)

    /** For JPA only (see the comment in User). */
    protected FoodProvider() {
    }

    public FoodProvider(String fullName, String email, String passwordHash, String phone, String address,
                        String businessName, ProviderType providerType, String licenseNumber) {
        super(fullName, email, passwordHash, phone, address); // fills the User (and Member) part first
        this.businessName = businessName;
        this.providerType = providerType;
        this.licenseNumber = licenseNumber;
    }

    /** The provider's id has a clear name in code too; it is the same number as getUserId(). */
    public Long getProviderId() {
        return getUserId();
    }

    public String getBusinessName() {
        return businessName;
    }

    public void setBusinessName(String businessName) {
        this.businessName = businessName;
    }

    public ProviderType getProviderType() {
        return providerType;
    }

    public void setProviderType(ProviderType providerType) {
        this.providerType = providerType;
    }

    public String getLicenseNumber() {
        return licenseNumber;
    }

    public void setLicenseNumber(String licenseNumber) {
        this.licenseNumber = licenseNumber;
    }

    public String getEventName() { return eventName; }
    public LocalDate getEventDate() { return eventDate; }
    public String getEventVenue() { return eventVenue; }

    /** Event details of an event organizer without a license. */
    public void setEvent(String eventName, LocalDate eventDate, String eventVenue) {
        this.eventName = eventName;
        this.eventDate = eventDate;
        this.eventVenue = eventVenue;
    }

    // ---------- ClaimParty: how a PROVIDER answers (see the interface) ----------

    @Override
    public String getDisplayName() { return businessName; }

    @Override
    public String getRoleLabel() { return "Food provider"; }

    @Override
    public String getCategoryLabel() { return providerType.getLabel(); }
}
