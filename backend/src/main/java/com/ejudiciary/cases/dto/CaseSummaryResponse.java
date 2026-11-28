package com.ejudiciary.cases.dto;

import java.time.LocalDateTime;
import java.util.List;

import com.ejudiciary.domain.CaseStatus;

/** One row of a case list (UC-03, UC-10, UC-11). nextHearing is the next SCHEDULED hearing, or null. */
public record CaseSummaryResponse(
        Long id,
        String caseNumber,
        String caseType,
        String title,
        CaseStatus status,
        List<String> parties,
        LocalDateTime nextHearing) {
}
