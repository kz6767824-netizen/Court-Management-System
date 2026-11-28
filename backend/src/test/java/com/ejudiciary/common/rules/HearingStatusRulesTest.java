package com.ejudiciary.common.rules;

import com.ejudiciary.domain.HearingStatus;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import static com.ejudiciary.domain.HearingStatus.ADJOURNED;
import static com.ejudiciary.domain.HearingStatus.COMPLETED;
import static com.ejudiciary.domain.HearingStatus.PENDING;
import static com.ejudiciary.domain.HearingStatus.SCHEDULED;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** UC-06, UC-07, UC-09 hearing status rules: ARCHITECTURE.md section 5. */
class HearingStatusRulesTest {

    /** The only legal status changes according to the contract. */
    private static final Set<List<HearingStatus>> LEGAL = Set.of(
            List.of(PENDING, SCHEDULED),
            List.of(SCHEDULED, COMPLETED),
            List.of(SCHEDULED, ADJOURNED),
            List.of(ADJOURNED, SCHEDULED));

    static Stream<Arguments> allPairs() {
        return Stream.of(HearingStatus.values())
                .flatMap(from -> Stream.of(HearingStatus.values()).map(to -> Arguments.of(from, to)));
    }

    /** status, canApprove, canAdjourn, canReschedule, canRecordOutcome, occupiesSlot */
    static Stream<Arguments> actionMatrix() {
        return Stream.of(
                Arguments.of(PENDING, true, false, false, false, true),
                Arguments.of(SCHEDULED, false, true, true, true, true),
                Arguments.of(ADJOURNED, false, false, true, false, false),
                Arguments.of(COMPLETED, false, false, false, false, false));
    }

    @ParameterizedTest(name = "{0} -> {1}")
    @MethodSource("allPairs")
    void canTransition_matchesContractForEveryPair(HearingStatus from, HearingStatus to) {
        assertEquals(LEGAL.contains(List.of(from, to)), HearingStatusRules.canTransition(from, to));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("actionMatrix")
    void actionChecks_matchContract(HearingStatus status, boolean approve, boolean adjourn,
                                    boolean reschedule, boolean outcome, boolean occupies) {
        assertEquals(approve, HearingStatusRules.canApprove(status), "canApprove");
        assertEquals(adjourn, HearingStatusRules.canAdjourn(status), "canAdjourn");
        assertEquals(reschedule, HearingStatusRules.canReschedule(status), "canReschedule");
        assertEquals(outcome, HearingStatusRules.canRecordOutcome(status), "canRecordOutcome");
        assertEquals(occupies, HearingStatusRules.occupiesSlot(status), "occupiesSlot");
    }

    @Test
    void initialStatusIsPending() {
        assertEquals(PENDING, HearingStatusRules.INITIAL_STATUS);
    }

    @Test
    void pendingCannotBeAdjourned() {
        assertFalse(HearingStatusRules.canAdjourn(PENDING));
        assertFalse(HearingStatusRules.canTransition(PENDING, ADJOURNED));
    }

    @Test
    void pendingCannotBeRescheduledOrCompleted() {
        assertFalse(HearingStatusRules.canReschedule(PENDING));
        assertFalse(HearingStatusRules.canRecordOutcome(PENDING));
        assertFalse(HearingStatusRules.canTransition(PENDING, COMPLETED));
    }

    @Test
    void adjournedHearingCanOnlyBeRescheduledBackToScheduled() {
        assertEquals(Set.of(SCHEDULED), HearingStatusRules.allowedFrom(ADJOURNED));
        assertFalse(HearingStatusRules.canRecordOutcome(ADJOURNED));
    }

    @Test
    void reschedulingAScheduledHearingIsNotAStatusChange() {
        assertTrue(HearingStatusRules.canReschedule(SCHEDULED));
        assertFalse(HearingStatusRules.canTransition(SCHEDULED, SCHEDULED));
    }

    @Test
    void completedIsTerminalAndCannotBeReopened() {
        assertTrue(HearingStatusRules.isTerminal(COMPLETED));
        assertEquals(Set.of(), HearingStatusRules.allowedFrom(COMPLETED));
        assertFalse(HearingStatusRules.canTransition(COMPLETED, SCHEDULED));
        assertFalse(HearingStatusRules.canTransition(COMPLETED, PENDING));
    }

    @Test
    void onlyCompletedIsTerminal() {
        for (HearingStatus status : HearingStatus.values()) {
            assertEquals(status == COMPLETED, HearingStatusRules.isTerminal(status), status.name());
        }
    }

    @Test
    void sameStatusIsNeverATransition() {
        for (HearingStatus status : HearingStatus.values()) {
            assertFalse(HearingStatusRules.canTransition(status, status), status + " -> itself");
        }
    }

    @Test
    void allowedFrom_listsExactlyTheLegalTargets() {
        assertEquals(Set.of(SCHEDULED), HearingStatusRules.allowedFrom(PENDING));
        assertEquals(Set.of(COMPLETED, ADJOURNED), HearingStatusRules.allowedFrom(SCHEDULED));
        assertEquals(Set.of(SCHEDULED), HearingStatusRules.allowedFrom(ADJOURNED));
        assertEquals(Set.of(), HearingStatusRules.allowedFrom(COMPLETED));
    }

    @Test
    void allowedFrom_isReadOnly() {
        Set<HearingStatus> result = HearingStatusRules.allowedFrom(PENDING);
        assertThrows(UnsupportedOperationException.class, () -> result.add(COMPLETED));
    }

    @Test
    void actionChecksAgreeWithTransitions() {
        for (HearingStatus status : HearingStatus.values()) {
            assertEquals(HearingStatusRules.canTransition(status, ADJOURNED),
                    HearingStatusRules.canAdjourn(status), "adjourn " + status);
            assertEquals(HearingStatusRules.canTransition(status, COMPLETED),
                    HearingStatusRules.canRecordOutcome(status), "outcome " + status);
        }
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThrows(NullPointerException.class, () -> HearingStatusRules.canTransition(null, PENDING));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.canTransition(PENDING, null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.allowedFrom(null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.canApprove(null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.canAdjourn(null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.canReschedule(null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.canRecordOutcome(null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.occupiesSlot(null));
        assertThrows(NullPointerException.class, () -> HearingStatusRules.isTerminal(null));
    }
}
