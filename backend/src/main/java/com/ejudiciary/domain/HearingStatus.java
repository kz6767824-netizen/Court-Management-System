package com.ejudiciary.domain;

/** Stored as text in hearing.status; legal transitions live in common/rules (section 5). */
public enum HearingStatus {
    PENDING,
    SCHEDULED,
    ADJOURNED,
    COMPLETED
}
