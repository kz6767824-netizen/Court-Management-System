package com.ejudiciary.cases.dto;

import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** POST /api/cases body (UC-02). */
public record RegisterCaseRequest(
        @NotBlank @Size(max = 40) String caseType,
        @NotBlank @Size(max = 200) String title,
        @Size(max = 2000) String description,
        @NotNull LocalDate filingDate,
        @NotEmpty @Valid List<PartyInput> parties) {
}
