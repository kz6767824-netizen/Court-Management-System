package com.ejudiciary.user.dto;

import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;

/** A user as shown to the administrator. Never carries the password hash. */
public record UserResponse(Long id, String username, String displayName, String contactNo, Role role,
        boolean active) {

    public static UserResponse of(UserAccount u) {
        return new UserResponse(u.getId(), u.getUsername(), u.getDisplayName(), u.getContactNo(), u.getRole(),
                u.isActive());
    }
}
