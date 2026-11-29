package com.ejudiciary.hearing.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AdjournRequest(@NotBlank @Size(max = 300) String reason) {
}
