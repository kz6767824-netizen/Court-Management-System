package com.ejudiciary.hearing.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ProposeHearingRequest(
        @NotNull Long caseId,
        @NotNull LocalDateTime scheduledAt,
        @Size(max = 60) String venue) {
}
