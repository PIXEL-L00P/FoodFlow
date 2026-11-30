package com.foodflow.foodflow_server.dto;

import com.foodflow.foodflow_server.model.AccountStatus;
import com.foodflow.foodflow_server.model.AdminRole;
import com.foodflow.foodflow_server.model.Administrator;
import com.foodflow.foodflow_server.model.Role;
import com.foodflow.foodflow_server.model.User;

/**
 * The safe copy of an account that services hand back after register or login
 * (never the password hash).
 *
 * Notice what is NOT here: passwordHash. Because pages only ever receive this record,
 * the hash can never reach a page, even by accident. That is the main reason controllers
 * use DTOs and never entities.
 */
public record UserResponse(
        Long userId,
        String fullName,
        String email,
        String phone,
        String address,
        Role role,
        AccountStatus accountStatus,
        String statusReason,
        AdminRole adminRole,          // OWNER / ADMIN for administrators; null for everyone else
        boolean mustChangePassword    // true while the account still has a temporary password
) {

    /** Copies only the safe fields from an entity into a new response record. */
    public static UserResponse from(User user) {
        AdminRole adminRole = (user instanceof Administrator admin) ? admin.getAdminRole() : null;
        return new UserResponse(
                user.getUserId(),
                user.getFullName(),
                user.getEmail(),
                user.getPhone(),
                user.getAddress(),
                Role.of(user),
                user.getAccountStatus(),
                user.getStatusReason(),
                adminRole,
                // only administrators can have a temporary password
                user instanceof Administrator admin && admin.isMustChangePassword()
        );
    }
}
