package com.ejudiciary.user.dto;

import jakarta.validation.constraints.Size;

/**
 * PUT /api/users/{id}. Only fields that are present change. username and role are not accepted here
 * (an unknown JSON property such as "role" is ignored). A non-blank password resets the password.
 */
public record UpdateUserRequest(
        @Size(max = 72) String password,
        @Size(max = 100) String displayName,
        @Size(max = 30) String contactNo,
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
