package com.ejudiciary.domain;

/** Stored as text in case_history_entry.event_type. */
public enum HistoryEventType {
    REGISTRATION,
    STATUS_UPDATE,
    HEARING_PROPOSED,
    HEARING_SCHEDULED,
    HEARING_RESCHEDULED,
    HEARING_ADJOURNED,
    OUTCOME_RECORDED,
    JUDGE_ASSIGNED,
    COUNSEL_ASSIGNED
}
