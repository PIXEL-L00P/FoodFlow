package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import org.hibernate.annotations.ColumnDefault;

import java.time.LocalDateTime;

/**
 * The part that food providers and recipient organizations SHARE, but administrators don't have
 * : the hierarchy is
 *
 *     «abstract» User                   common to all three: login, contact, status, review, last login
 *        ├── Administrator              admin only: role, temporary password
 *        └── «abstract» Member          common to provider + recipient only (this class)
 *               ├── FoodProvider
 *               └── RecipientOrganization
 *
 * So an administrator object no longer carries an empty NID, a document or "show my phone" boxes.
 *
 * @MappedSuperclass (not @Entity): Member is a Java class whose fields are COPIED into the tables of its
 * subclasses, so food_provider and recipient_organization each get these columns. There is no "member"
 * table. Why: a separate table would add one more join on every provider/recipient read, and existing
 * databases would need a new table filled in before its foreign keys could be created. The id still comes
 * from User (provider_id / organization_id = users.user_id), exactly as before.
 *
 * abstract: nobody is "just a Member"; implements ClaimParty: every member is one side of a claim, and
 * each subclass says how it answers getDisplayName(), getRoleLabel() and getCategoryLabel().
 */
@MappedSuperclass
public abstract class Member extends User implements ClaimParty {

    // ---------- Verification details ----------
    // Filled only for accounts WITHOUT a license/registration number, so an administrator can check them.
    // Shown ONLY on administrator pages, never to other users.

    // National ID number of a volunteer. Only its FORMAT is checked (10, 13 or 17 digits); there is no
    // connection to the government database. Number only: we never store an ID card photo.
    @Column(length = 17)
    private String nidNumber;

    // Someone who can confirm the volunteer (e.g. the NGO they work with). The admin may call them.
    @Column(length = 100)
    private String referenceName;

    @Column(length = 30)
    private String referencePhone;

    // "What do you do?" in the user's own words.
    @Column(length = 500)
    private String verificationNote;

    // Uploaded supporting document (receipt, letter, certificate). The FILE is saved in
    // uploads/verification/; the table stores only where it is and its original name.
    @Column(length = 255)
    private String documentPath;

    @Column(length = 255)
    private String documentOriginalName;

    // When the user ticked "I have read and agree to the platform rules" at registration. Empty for accounts
    // made before the tick box existed. Kept as a record: nobody can later say they never agreed.
    // (Administrators never register, so this belongs here, not in User.)
    private LocalDateTime rulesAcceptedAt;

    // Public profiles: three separate tick boxes on My profile, all off by default. Each decides whether
    // OTHER logged-in users see that one detail on the public profile. Administrators have no public profile.
    // @ColumnDefault("0"): the tables already have rows, and a new NOT NULL column needs a value for them.
    @Column(nullable = false)
    @ColumnDefault("0")
    private boolean showNameOnProfile;

    @Column(nullable = false)
    @ColumnDefault("0")
    private boolean showPhoneOnProfile;

    @Column(nullable = false)
    @ColumnDefault("0")
    private boolean showEmailOnProfile;

    // Negative marks (business rule "Negative marks"): both providers and recipients have them, so it is written
    // ONCE here instead of twice. Changed ONLY by NegativeMarkService, which also records each event in mark_event.
    // The column keeps its old place and name (food_provider.negative_mark_count, recipient_organization...).
    @Column(nullable = false)
    @ColumnDefault("0")
    private int negativeMarkCount = 0;

    /** For JPA only (see the comment in User). */
    protected Member() {
    }

    protected Member(String fullName, String email, String passwordHash, String phone, String address) {
        super(fullName, email, passwordHash, phone, address);
    }

    // ---------- Getters and setters ----------

    public String getNidNumber() { return nidNumber; }
    public void setNidNumber(String nidNumber) { this.nidNumber = nidNumber; }

    public String getReferenceName() { return referenceName; }
    public void setReferenceName(String referenceName) { this.referenceName = referenceName; }

    public String getReferencePhone() { return referencePhone; }
    public void setReferencePhone(String referencePhone) { this.referencePhone = referencePhone; }

    public String getVerificationNote() { return verificationNote; }
    public void setVerificationNote(String verificationNote) { this.verificationNote = verificationNote; }

    public String getDocumentPath() { return documentPath; }
    public String getDocumentOriginalName() { return documentOriginalName; }

    /** Remembers the uploaded document (path on the server + the file name the user chose). */
    public void setDocument(String documentPath, String documentOriginalName) {
        this.documentPath = documentPath;
        this.documentOriginalName = documentOriginalName;
    }

    public LocalDateTime getRulesAcceptedAt() { return rulesAcceptedAt; }

    /** Called by AuthService.register: the register form only gets there if the rules tick box was ticked. */
    public void acceptRules(LocalDateTime when) { this.rulesAcceptedAt = when; }

    public boolean isShowNameOnProfile() { return showNameOnProfile; }
    public void setShowNameOnProfile(boolean show) { this.showNameOnProfile = show; }

    public boolean isShowPhoneOnProfile() { return showPhoneOnProfile; }
    public void setShowPhoneOnProfile(boolean show) { this.showPhoneOnProfile = show; }

    public boolean isShowEmailOnProfile() { return showEmailOnProfile; }
    public void setShowEmailOnProfile(boolean show) { this.showEmailOnProfile = show; }

    @Override
    public int getNegativeMarkCount() { return negativeMarkCount; }

    /** Only NegativeMarkService should call this (it also records the event). */
    public void setNegativeMarkCount(int negativeMarkCount) { this.negativeMarkCount = negativeMarkCount; }
}
