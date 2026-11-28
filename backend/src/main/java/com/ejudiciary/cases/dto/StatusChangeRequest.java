package com.ejudiciary.cases.dto;

import com.ejudiciary.domain.CaseStatus;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** PATCH /api/cases/{id}/status body (UC-05). */
public record StatusChangeRequest(
        @NotNull CaseStatus newStatus,
        @NotBlank @Size(max = 300) String reason) {
}
