package com.ejudiciary.cases.dto;

import com.ejudiciary.domain.PartyRole;

import jakarta.validation.constraints.NotNull;

/** One party of a new case (UC-02). lawyerId is optional: counsel can also be assigned later (UC-04). */
public record PartyInput(
        @NotNull Long litigantId,
        @NotNull PartyRole partyRole,
        Long lawyerId) {
}
