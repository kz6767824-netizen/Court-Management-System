package com.ejudiciary.user.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** PATCH /api/users/{id}/role: the new role plus its profile fields (needed only if the user never held that role). */
public record ChangeRoleRequest(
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
