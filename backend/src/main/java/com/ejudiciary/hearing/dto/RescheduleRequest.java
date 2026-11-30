package com.ejudiciary.hearing.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record RescheduleRequest(
        @NotNull LocalDateTime newDateTime,
        @NotBlank @Size(max = 300) String reason) {
}
