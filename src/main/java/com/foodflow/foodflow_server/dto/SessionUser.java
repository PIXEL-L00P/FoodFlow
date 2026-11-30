package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.AdminRole;
import com.foodflow.foodflow_server.model.Role;
import java.io.Serializable;

/**
 * Who is logged in. Stored in the HTTP session under the name "currentUser".
 *
 * How login "remembers" you: after a correct email + password, the server puts this small object
 * into your SESSION (memory on the server, linked to your browser by a cookie). On every later
 * page, the server reads it back to know who you are and which role you have.
 * Only safe fields are kept here: never the password or its hash.
 *
 * Serializable: lets the server save sessions to disk if it restarts (a session requirement).
 */
public record SessionUser(Long userId, String fullName, String email, Role role,
                          AdminRole adminRole, boolean mustChangePassword) implements Serializable {

    public static final String SESSION_KEY = "currentUser";

    /** Builds it from the safe login result. */
    public static SessionUser from(UserResponse user) {
        return new SessionUser(user.userId(), user.fullName(), user.email(), user.role(),
                user.adminRole(), user.mustChangePassword());
    }

    /** A copy after the password was changed: no longer forced to change it. */
    public SessionUser withPasswordChanged() {
        return new SessionUser(userId, fullName, email, role, adminRole, false);
    }

    /** A copy with a new name (after the user edited their profile). */
    public SessionUser withFullName(String newFullName) {
        return new SessionUser(userId, newFullName, email, role, adminRole, mustChangePassword);
    }

    public boolean isOwner() {
        return adminRole == AdminRole.OWNER;
    }

    /** Friendly role name for pages. */
    public String roleLabel() {
        return switch (role) {
            case FOOD_PROVIDER -> "Food provider";
            case RECIPIENT_ORGANIZATION -> "Recipient organization";
            case ADMINISTRATOR -> isOwner() ? AdminRole.OWNER.getLabel() : AdminRole.ADMIN.getLabel();
        };
    }
}
