package com.ejudiciary.cases;

import java.time.LocalDate;

import com.ejudiciary.domain.CaseStatus;

/** Optional filters for UC-03. Every field may be null. */
public record CaseSearchCriteria(
        String caseNumber,
        String caseType,
        CaseStatus status,
        String party,
        LocalDate from,
        LocalDate to) {

    public static CaseSearchCriteria none() {
        return new CaseSearchCriteria(null, null, null, null, null, null);
    }
}
