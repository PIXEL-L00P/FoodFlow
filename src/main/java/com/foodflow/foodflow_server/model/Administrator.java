package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrimaryKeyJoinColumn;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;


/**
 * An administrator. Admins do NOT check every account: they only handle FLAGGED items
 * (reviewFlaggedAccount, reviewFlaggedDonation, verifyDistributionProof). Those actions
 * are written in services, not here.
 *
 * Stored in "users" + "administrator", linked by the same id number (named "admin_id").
 * "When" the admin was created is User.createdAt; "who" created them is createdBy below.
 */
@Entity
@Table(name = "administrator")
@PrimaryKeyJoinColumn(name = "admin_id")
public class Administrator extends User {

    // OWNER or ADMIN.
    // The column already existed as VARCHAR(50), so storing the enum's name fits without any change.
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 50)
    private AdminRole adminRole;

    /*
     * Which administrator added this one.
     * Empty for the OWNER, who is created by the /setup page, not by another admin.
     * The column created_by_admin_id is a foreign key back to this same table.
     */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by_admin_id")
    private Administrator createdBy;

    /**
     * True while this admin still has the TEMPORARY password the supreme admin gave them.
     * Until it is changed, every page sends them to /change-password. It lives here
     * because only administrators ever get a temporary password. @ColumnDefault("0"): the administrator table
     * already has rows, and a new NOT NULL column needs a value for them, so the database fills in 0 (false).
     */
    @Column(nullable = false)
    @org.hibernate.annotations.ColumnDefault("0")
    private boolean mustChangePassword;

    /** For JPA only (see the comment in User). */
    protected Administrator() {
    }

    public Administrator(String fullName, String email, String passwordHash, String phone, String address,
                         AdminRole adminRole, Administrator createdBy) {
        super(fullName, email, passwordHash, phone, address);
        this.adminRole = adminRole;
        this.createdBy = createdBy;
    }

    /** Same number as getUserId(), with a role-specific name. */
    public Long getAdminId() {
        return getUserId();
    }

    public AdminRole getAdminRole() {
        return adminRole;
    }

    public void setAdminRole(AdminRole adminRole) {
        this.adminRole = adminRole;
    }

    public Administrator getCreatedBy() {
        return createdBy;
    }

    public boolean isMustChangePassword() {
        return mustChangePassword;
    }

    public void setMustChangePassword(boolean mustChangePassword) {
        this.mustChangePassword = mustChangePassword;
    }
}
