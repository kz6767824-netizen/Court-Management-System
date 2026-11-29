package com.ejudiciary.assignment.dto;

import jakarta.validation.constraints.NotNull;

/** POST /api/cases/{id}/assignments/judge */
public record AssignJudgeRequest(@NotNull(message = "is required") Long judgeId) {
}
