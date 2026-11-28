package com.ejudiciary.common.rules;

import com.ejudiciary.domain.CaseStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ejudiciary.domain.CaseStatus.CLOSED;
import static com.ejudiciary.domain.CaseStatus.DISPOSED;
import static com.ejudiciary.domain.CaseStatus.FILED;
import static com.ejudiciary.domain.CaseStatus.IN_PROGRESS;
import static com.ejudiciary.domain.CaseStatus.JUDGMENT_RESERVED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-05 (Update Case Status) rules: ARCHITECTURE.md section 5. */
class CaseStatusRulesTest {

    /** The only legal transitions according to the contract. */
    private static final Set<List<CaseStatus>> LEGAL = Set.of(
            List.of(FILED, IN_PROGRESS),
            List.of(IN_PROGRESS, JUDGMENT_RESERVED),
            List.of(JUDGMENT_RESERVED, DISPOSED),
            List.of(DISPOSED, CLOSED),
            List.of(IN_PROGRESS, DISPOSED));

    static Stream<Arguments> allPairs() {
        return Stream.of(CaseStatus.values())
                .flatMap(from -> Stream.of(CaseStatus.values()).map(to -> Arguments.of(from, to)));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("allPairs")
    void canTransition_matchesContractForEveryPair(CaseStatus from, CaseStatus to) {
        boolean expected = LEGAL.contains(List.of(from, to));
        assertEquals(expected, CaseStatusRules.canTransition(from, to));
    }

    @Test
    void initialStatusIsFiled() {
        assertEquals(FILED, CaseStatusRules.INITIAL_STATUS);
    }

    @Test
    void shortcutFromInProgressToDisposedIsLegal() {
        assertTrue(CaseStatusRules.canTransition(IN_PROGRESS, DISPOSED));
    }

    @Test
    void cannotSkipStatusesFromFiled() {
        assertFalse(CaseStatusRules.canTransition(FILED, JUDGMENT_RESERVED));
        assertFalse(CaseStatusRules.canTransition(FILED, DISPOSED));
        assertFalse(CaseStatusRules.canTransition(FILED, CLOSED));
    }

    @Test
    void cannotGoBackwards() {
        assertFalse(CaseStatusRules.canTransition(IN_PROGRESS, FILED));
        assertFalse(CaseStatusRules.canTransition(DISPOSED, IN_PROGRESS));
        assertFalse(CaseStatusRules.canTransition(CLOSED, DISPOSED));
    }

    @Test
    void sameStatusIsNotATransition() {
        for (CaseStatus status : CaseStatus.values()) {
            assertFalse(CaseStatusRules.canTransition(status, status), status + " -> itself");
        }
    }

    @Test
    void allowedFrom_listsExactlyTheLegalTargets() {
        assertEquals(Set.of(IN_PROGRESS), CaseStatusRules.allowedFrom(FILED));
        assertEquals(Set.of(JUDGMENT_RESERVED, DISPOSED), CaseStatusRules.allowedFrom(IN_PROGRESS));
        assertEquals(Set.of(DISPOSED), CaseStatusRules.allowedFrom(JUDGMENT_RESERVED));
        assertEquals(Set.of(CLOSED), CaseStatusRules.allowedFrom(DISPOSED));
        assertEquals(Set.of(), CaseStatusRules.allowedFrom(CLOSED));
    }

    @Test
    void allowedFrom_isReadOnly() {
        Set<CaseStatus> result = CaseStatusRules.allowedFrom(FILED);
        assertThrows(UnsupportedOperationException.class, () -> result.add(CLOSED));
    }

    @Test
    void onlyClosedIsTerminal() {
        for (CaseStatus status : CaseStatus.values()) {
            assertEquals(status == CLOSED, CaseStatusRules.isTerminal(status), status.name());
        }
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> CaseStatusRules.canTransition(null, FILED));
        assertThrows(NullPointerException.class, () -> CaseStatusRules.canTransition(FILED, null));
        assertThrows(NullPointerException.class, () -> CaseStatusRules.allowedFrom(null));
        assertThrows(NullPointerException.class, () -> CaseStatusRules.isTerminal(null));
    }
}
