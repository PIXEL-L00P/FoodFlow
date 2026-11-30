package com.foodflow.foodflow_server.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * The common part of EVERY account: food providers, recipient organizations and administrators.
 * Only what all three share lives here; what only providers and recipients share is in Member,
 * what only administrators have is in Administrator.
 *
 * @Entity  -> Hibernate (JPA) turns this class into a database table and each object into one row.
 * @Table   -> the table is called "users". Plain "user" is a reserved word in MySQL/MariaDB
 *             and causes confusing SQL errors, so we use the plural.
 * @Inheritance(JOINED) -> how a Java class hierarchy is stored in tables:
 *             the shared fields (email, password, ...) live ONCE in "users", and each subclass
 *             gets its own small table with only its extra fields. A provider's full data =
 *             its row in "users" JOINED with its row in "food_provider" (same id number).
 *
 * abstract  -> nobody is "just a User"; every account is one of the three roles, so Java
 *             doesn't allow "new User(...)". Only the subclasses can be created.
 *
 * Note: actions such as (register, login, ...) are NOT here. Entities only hold data;
 * the actions will live in service classes.
 */
@Entity
@Table(name = "users")
@Inheritance(strategy = InheritanceType.JOINED)
public abstract class User {

    // ---------- Fields (each becomes a column) ----------
    // ALL fields are private: other classes must go through getters/setters (encapsulation).

    /**
     * Primary key: the unique number of each account.
     * IDENTITY = the database's AUTO_INCREMENT picks the next number (1, 2, 3, ...),
     * so two people registering at the same moment can never get the same id.
     */
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "user_id")
    private Long userId;

    // nullable = false -> the column is NOT NULL: the database itself refuses a row without it.
    // length = 100     -> VARCHAR(100) in SQL.
    @Column(nullable = false, length = 100)
    private String fullName;

    // unique = true -> the database refuses a second account with the same email
    //. Login uses the email.
    @Column(nullable = false, unique = true, length = 150)
    private String email;

    // We NEVER store the real password. Only its BCrypt hash (a 60-character one-way scramble)
    // is saved here, so even someone reading the database can't learn anyone's password.
    // Hibernate names the column "password_hash" (camelCase -> snake_case automatically).
    @Column(nullable = false, length = 100)
    private String passwordHash;

    @Column(length = 30)
    private String phone;

    // The ONE address for every role (we dropped FoodProvider.businessAddress to avoid duplicates).
    @Column(length = 255)
    private String address;

    // EnumType.STRING stores the word ("ACTIVE"), not a number (0, 1, 2).
    // With numbers, adding a new value in the middle of the enum later would silently
    // change the meaning of every old row. Words also stay readable in phpMyAdmin.
    // @JdbcTypeCode(VARCHAR): store it in a normal VARCHAR column instead of MariaDB's special
    // ENUM('ACTIVE',...) column type, so it looks like every other text column in phpMyAdmin.
    // Hibernate still adds a CHECK rule: account_status IN ('ACTIVE','PENDING_REVIEW','REJECTED','SUSPENDED'),
    // so the database itself refuses a typo. Remember: ddl-auto=update never changes an existing
    // column or rule. If we ever ADD a value to this enum, we must drop that CHECK rule once
    // with one SQL line (ALTER TABLE users DROP CONSTRAINT account_status).
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private AccountStatus accountStatus;

    // Why the account is PENDING_REVIEW or REJECTED (e.g. "license number missing").
    // Empty (NULL) when the account is simply ACTIVE.
    @Column(length = 500)
    private String statusReason;

    // updatable = false -> once saved, Hibernate never changes this column again.
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;


    // ---------- Review (filled by the "Flagged accounts" page) ----------

    // WHO reviewed the account. Foreign key reviewed_by_admin_id -> administrator.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by_admin_id")
    private Administrator reviewedByAdmin;

    // WHEN it was reviewed (or when an admin last changed the status).
    private LocalDateTime reviewedAt;

    // ---------- Activity ----------
    // When the user last logged in successfully. Empty until their first login.
    // Other users see only a rough label ("Active this week", see ActivityLabel); admins see the date.
    // Nobody is ever blocked for being inactive: this is information, not a rule.
    private LocalDateTime lastLoginAt;

    // ---------- Constructors ----------

    /**
     * JPA needs a no-argument constructor: when it reads a row from the database,
     * it first creates an empty object, then fills in the fields.
     * "protected" lets JPA and subclasses use it, but not the rest of our code.
     */
    protected User() {
    }

    /** Used by the subclass constructors (via super(...)) when a new account registers. */
    protected User(String fullName, String email, String passwordHash, String phone, String address) {
        this.fullName = fullName;
        this.email = email;
        this.passwordHash = passwordHash;
        this.phone = phone;
        this.address = address;
    }

    /**
     * @PrePersist = JPA calls this automatically just BEFORE the row is first inserted.
     * So every account gets its creation time without anyone remembering to set it.
     * Safety default: if no status was set, the account starts PENDING_REVIEW (locked)
     * rather than ACTIVE. The verification service normally sets it.
     */
    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now();
        if (this.accountStatus == null) {
            this.accountStatus = AccountStatus.PENDING_REVIEW;
        }
    }

    // ---------- Getters and setters ----------
    // No setUserId(): the database chooses the id, our code must never change it.
    // No setCreatedAt(): it is set once by onCreate().

    public Long getUserId() {
        return userId;
    }

    public String getFullName() {
        return fullName;
    }

    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    /** Needed by the login service to compare hashes. It is never put into a DTO/JSON. */
    public String getPasswordHash() {
        return passwordHash;
    }

    public void setPasswordHash(String passwordHash) {
        this.passwordHash = passwordHash;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getAddress() {
        return address;
    }

    public void setAddress(String address) {
        this.address = address;
    }

    public AccountStatus getAccountStatus() {
        return accountStatus;
    }

    public void setAccountStatus(AccountStatus accountStatus) {
        this.accountStatus = accountStatus;
    }

    public String getStatusReason() {
        return statusReason;
    }

    public void setStatusReason(String statusReason) {
        this.statusReason = statusReason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Administrator getReviewedByAdmin() { return reviewedByAdmin; }
    public LocalDateTime getReviewedAt() { return reviewedAt; }

    public LocalDateTime getLastLoginAt() { return lastLoginAt; }

    /** Called by AuthService after a successful login. */
    public void recordLogin(LocalDateTime when) { this.lastLoginAt = when; }

    /** Records the administrator's decision time and who made it. */
    public void markReviewed(Administrator admin, LocalDateTime when) {
        this.reviewedByAdmin = admin;
        this.reviewedAt = when;
    }
}
