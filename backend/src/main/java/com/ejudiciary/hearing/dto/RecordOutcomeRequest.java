package com.ejudiciary.hearing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RecordOutcomeRequest(
        @NotBlank @Size(max = 40) String outcomeType,
        @Size(max = 2000) String details) {
}
