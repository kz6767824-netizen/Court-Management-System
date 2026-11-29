package com.ejudiciary.assignment.dto;

import jakarta.validation.constraints.NotNull;

/** POST /api/cases/{id}/assignments/counsel */
public record AssignCounselRequest(
        @NotNull(message = "is required") Long casePartyId,
        @NotNull(message = "is required") Long lawyerId) {
}
