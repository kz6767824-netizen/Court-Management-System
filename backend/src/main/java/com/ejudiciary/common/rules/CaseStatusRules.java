package com.ejudiciary.common.rules;

import com.ejudiciary.domain.CaseStatus;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * Case status state machine (ARCHITECTURE.md section 5).
 * Pure Java, no Spring. Services call this and translate a "false" into HTTP 409.
 *
 * Legal transitions:
 *   FILED -> IN_PROGRESS -> JUDGMENT_RESERVED -> DISPOSED -> CLOSED
 *   IN_PROGRESS -> DISPOSED
 * Nothing else is legal (no self-transitions, no going backwards, CLOSED is terminal).
 */
public final class CaseStatusRules {

    /** UC-02: every newly registered case starts here. */
    public static final CaseStatus INITIAL_STATUS = CaseStatus.FILED;

    private static final Map<CaseStatus, Set<CaseStatus>> ALLOWED = buildTransitions();

    private CaseStatusRules() {
    }

    private static Map<CaseStatus, Set<CaseStatus>> buildTransitions() {
        Map<CaseStatus, Set<CaseStatus>> map = new EnumMap<>(CaseStatus.class);
        map.put(CaseStatus.FILED, EnumSet.of(CaseStatus.IN_PROGRESS));
        map.put(CaseStatus.IN_PROGRESS, EnumSet.of(CaseStatus.JUDGMENT_RESERVED, CaseStatus.DISPOSED));
        map.put(CaseStatus.JUDGMENT_RESERVED, EnumSet.of(CaseStatus.DISPOSED));
        map.put(CaseStatus.DISPOSED, EnumSet.of(CaseStatus.CLOSED));
        map.put(CaseStatus.CLOSED, EnumSet.noneOf(CaseStatus.class));
        return map;
    }

    /** UC-05: true if moving a case from {@code from} to {@code to} is legal. */
    public static boolean canTransition(CaseStatus from, CaseStatus to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        return ALLOWED.get(from).contains(to);
    }

    /** UC-05 step "allowed transitions": the statuses reachable from {@code from}. Read-only. */
    public static Set<CaseStatus> allowedFrom(CaseStatus from) {
        Objects.requireNonNull(from, "from");
        return Collections.unmodifiableSet(ALLOWED.get(from));
    }

    /** True when no further status change is possible. */
    public static boolean isTerminal(CaseStatus status) {
        Objects.requireNonNull(status, "status");
        return ALLOWED.get(status).isEmpty();
    }
}
