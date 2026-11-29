package com.ejudiciary.causelist.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

public record GenerateCauseListRequest(@NotNull LocalDate date) {
}
