package com.ejudiciary.domain;

/** Stored as text in court_case.current_status; legal transitions live in common/rules (ARCHITECTURE.md section 5). */
public enum CaseStatus {
    FILED,
    IN_PROGRESS,
    JUDGMENT_RESERVED,
    DISPOSED,
    CLOSED
}
