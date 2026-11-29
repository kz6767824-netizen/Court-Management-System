package com.ejudiciary.user.dto;

/** The role-specific profile fields as they arrive in requests (all optional here; the service checks which are required). */
public record ProfileFields(String adminId, String employeeId, String judgeNumber, String designation,
        String courtroomNo, String barNumber, String chamberAddress, String litigantNumber, String nationalId,
        String address) {
}
