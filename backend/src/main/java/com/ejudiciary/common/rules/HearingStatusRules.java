package com.ejudiciary.common.rules;

import com.ejudiciary.domain.HearingStatus;

import java.util.Collections;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Hearing status state machine (ARCHITECTURE.md section 5).
 * Pure Java, no Spring. Services call this and translate a "false" into HTTP 409.
 *
 * Legal status changes:
 *   PENDING   -> SCHEDULED   (UC-06 approve)
 *   SCHEDULED -> COMPLETED   (UC-09 record outcome)
 *   SCHEDULED -> ADJOURNED   (UC-07 adjourn, scheduled_at becomes NULL)
 *   ADJOURNED -> SCHEDULED   (UC-07 reschedule with a new date)
 * Rescheduling a SCHEDULED hearing keeps it SCHEDULED (a new date, not a status change).
 * PENDING cannot be adjourned or rescheduled. COMPLETED is terminal.
 */
public final class HearingStatusRules {

    /** UC-06: a hearing proposed by the clerk starts here until the judge approves it. */
    public static final HearingStatus INITIAL_STATUS = HearingStatus.PENDING;

    private HearingStatusRules() {
    }

    /** True if the hearing status itself may change from {@code from} to {@code to}. */
    public static boolean canTransition(HearingStatus from, HearingStatus to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return (from == HearingStatus.PENDING && to == HearingStatus.SCHEDULED)
                || (from == HearingStatus.SCHEDULED && to == HearingStatus.COMPLETED)
                || (from == HearingStatus.SCHEDULED && to == HearingStatus.ADJOURNED)
                || (from == HearingStatus.ADJOURNED && to == HearingStatus.SCHEDULED);
    }

    /** The statuses reachable from {@code from} by a status change. Read-only. */
    public static Set<HearingStatus> allowedFrom(HearingStatus from) {
        Objects.requireNonNull(from, "from");
        Set<HearingStatus> result = EnumSet.noneOf(HearingStatus.class);
        for (HearingStatus candidate : HearingStatus.values()) {
            if (canTransition(from, candidate)) {
                result.add(candidate);
            }
        }
        return Collections.unmodifiableSet(result);
    }

    /** UC-06: the judge may approve only a PENDING hearing. */
    public static boolean canApprove(HearingStatus status) {
        Objects.requireNonNull(status, "status");
        return status == HearingStatus.PENDING;
    }

    /** UC-07: only a SCHEDULED hearing can be adjourned (PENDING cannot). */
    public static boolean canAdjourn(HearingStatus status) {
        Objects.requireNonNull(status, "status");
        return status == HearingStatus.SCHEDULED;
    }

    /** UC-07: a SCHEDULED hearing gets a new date; an ADJOURNED one gets a date and becomes SCHEDULED. */
    public static boolean canReschedule(HearingStatus status) {
        Objects.requireNonNull(status, "status");
        return status == HearingStatus.SCHEDULED || status == HearingStatus.ADJOURNED;
    }

    /** UC-09: an outcome can be recorded only for a SCHEDULED hearing. */
    public static boolean canRecordOutcome(HearingStatus status) {
        Objects.requireNonNull(status, "status");
        return status == HearingStatus.SCHEDULED;
    }

    /**
     * Double-booking (section 5): only PENDING and SCHEDULED hearings occupy a judge's slot.
     * Used by the service when it checks for a clash before saving.
     */
    public static boolean occupiesSlot(HearingStatus status) {
        Objects.requireNonNull(status, "status");
        return status == HearingStatus.PENDING || status == HearingStatus.SCHEDULED;
    }

    /** True when no further status change is possible (only COMPLETED). */
    public static boolean isTerminal(HearingStatus status) {
        return allowedFrom(status).isEmpty();
    }
}
