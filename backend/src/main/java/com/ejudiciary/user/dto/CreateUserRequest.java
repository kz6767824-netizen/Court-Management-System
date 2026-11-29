package com.ejudiciary.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** POST /api/users. role is a String so an unknown role is a 422 like every other validation error. */
public record CreateUserRequest(
        @NotBlank @Size(min = 3, max = 50) String username,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 100) String displayName,
        @Size(max = 30) String contactNo,
        @NotBlank String role,
        @Size(max = 30) String adminId,
        @Size(max = 30) String employeeId,
        @Size(max = 30) String judgeNumber,
        @Size(max = 80) String designation,
        @Size(max = 20) String courtroomNo,
        @Size(max = 30) String barNumber,
        @Size(max = 200) String chamberAddress,
        @Size(max = 30) String litigantNumber,
        @Size(max = 20) String nationalId,
        @Size(max = 200) String address) {

    public ProfileFields profile() {
        return new ProfileFields(adminId, employeeId, judgeNumber, designation, courtroomNo, barNumber,
                chamberAddress, litigantNumber, nationalId, address);
    }
}
