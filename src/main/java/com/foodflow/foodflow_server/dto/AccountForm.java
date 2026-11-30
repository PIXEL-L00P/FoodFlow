package com.foodflow.foodflow_server.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * The fields EVERY account form has (owner setup, provider and recipient registration).
 * The role-specific forms extend this class and add their own fields.
 *
 * Why a normal class with getters/setters and not a record?
 * An HTML form is filled in by Spring field by field (setEmail(...), setPhone(...)), and
 * Thymeleaf's th:field reads the values back with getEmail() etc. to refill the form after an
 * error. A plain class with getters and setters supports both directions.
 *
 * The annotations are checked when the controller receives the form (@Valid). Each failure
 * becomes a message shown next to its input on the page.
 */
public class AccountForm {

    @NotBlank(message = "Please enter your full name")
    @Size(max = 100, message = "Full name must be at most 100 characters")
    private String fullName;

    @NotBlank(message = "Please enter your email address")
    @Email(message = "Please enter a valid email address")
    @Size(max = 150, message = "Email must be at most 150 characters")
    private String email;

    // Max 72: BCrypt only uses the first 72 bytes, so a longer password would be silently cut.
    // No @NotBlank here: an empty password box ("") already fails min = 8, and two messages for
    // one empty box would look messy. @NotNull only catches a request with no password field at all.
    @NotNull(message = "Please choose a password")
    @Size(min = 8, max = 72, message = "Password must be 8 to 72 characters")
    private String password;

    // Checked against password in the controller ("Passwords do not match").
    @NotBlank(message = "Please type the password again")
    private String confirmPassword;

    // Digits, spaces, + and - only, e.g. "+880 1711-000000". Needed so the other side can call
    // after a claim is approved. The pattern also accepts "" (^$|...) so an EMPTY box shows only
    // the @NotBlank message, not two messages.
    @NotBlank(message = "Please enter a phone number")
    @Pattern(regexp = "^$|^[0-9+\\- ]{6,30}$", message = "Use digits, spaces, + or - only (6 to 30 characters)")
    private String phone;

    @NotBlank(message = "Please enter your address")
    @Size(max = 255, message = "Address must be at most 255 characters")
    private String address;

    public String getFullName() { return fullName; }
    public void setFullName(String fullName) { this.fullName = fullName; }

    public String getEmail() { return email; }
    public void setEmail(String email) { this.email = email; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public String getConfirmPassword() { return confirmPassword; }
    public void setConfirmPassword(String confirmPassword) { this.confirmPassword = confirmPassword; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }

    /** True when both password boxes contain the same text. */
    public boolean passwordsMatch() {
        return password != null && password.equals(confirmPassword);
    }
}
