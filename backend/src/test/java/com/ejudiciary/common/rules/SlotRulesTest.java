package com.ejudiciary.common.rules;

import com.ejudiciary.common.rules.SlotRules.Violation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * UC-06 / UC-07 slot rules: ARCHITECTURE.md section 5.
 * "Now" is fixed to Monday 2026-11-30 10:00 in Asia/Karachi, so the calendar below is:
 * Fri 27 Nov (past), Sat 28, Sun 29, Mon 30 (today), Tue 1 Dec, Fri 4 Dec, Sat 5 Dec, Sun 6 Dec, Mon 7 Dec.
 */
class SlotRulesTest {

    private static final ZoneId KARACHI = ZoneId.of("Asia/Karachi");
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 30, 10, 0);

    private static Clock clockAt(LocalDateTime local) {
        return Clock.fixed(local.atZone(KARACHI).toInstant(), KARACHI);
    }

    private static SlotRules rules() {
        return SlotRules.withDefaults(clockAt(NOW));
    }

    private static LocalDateTime at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute);
    }

    // ---------- defaults ----------

    @Test
    void defaultsMatchContract() {
        assertEquals(ZoneId.of("Asia/Karachi"), SlotRules.DEFAULT_ZONE);
        assertEquals(LocalTime.of(9, 0), SlotRules.DEFAULT_DAY_START);
        assertEquals(LocalTime.of(16, 0), SlotRules.DEFAULT_DAY_END);
        assertEquals(30, SlotRules.DEFAULT_SLOT_MINUTES);
        assertEquals(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY), SlotRules.DEFAULT_WORKING_DAYS);
        assertEquals(SlotRules.DEFAULT_ZONE, SlotRules.defaultClock().getZone());
    }

    // ---------- boundary tests required by the task ----------

    @Test
    void nineOClockIsValid() {
        assertTrue(rules().isValidSlot(at(1, 9, 0)));
        assertEquals(Optional.empty(), rules().violation(at(1, 9, 0)));
    }

    @Test
    void sixteenHundredIsNotValid() {
        assertFalse(rules().isValidSlot(at(1, 16, 0)));
        assertEquals(Optional.of(Violation.OUTSIDE_HOURS), rules().violation(at(1, 16, 0)));
    }

    @Test
    void lastSlotStartsAtFifteenThirty() {
        assertTrue(rules().isValidSlot(at(1, 15, 30)));
    }

    @Test
    void nineFifteenIsNotAligned() {
        assertFalse(rules().isValidSlot(at(1, 9, 15)));
        assertEquals(Optional.of(Violation.NOT_ALIGNED), rules().violation(at(1, 9, 15)));
    }

    @Test
    void saturdayIsNotAWorkingDay() {
        assertFalse(rules().isValidSlot(at(5, 9, 0)));
        assertEquals(Optional.of(Violation.NOT_WORKING_DAY), rules().violation(at(5, 9, 0)));
    }

    @Test
    void sundayIsNotAWorkingDay() {
        assertEquals(Optional.of(Violation.NOT_WORKING_DAY), rules().violation(at(6, 10, 0)));
    }

    @Test
    void fridayIsAWorkingDay() {
        assertTrue(rules().isValidSlot(at(4, 9, 0)));
    }

    @Test
    void pastTimeIsNotValid() {
        LocalDateTime lastFriday = LocalDateTime.of(2026, 11, 27, 10, 0);
        assertFalse(rules().isValidSlot(lastFriday));
        assertEquals(Optional.of(Violation.IN_PAST), rules().violation(lastFriday));
    }

    @Test
    void earlierTodayIsInThePast() {
        LocalDateTime earlierToday = LocalDateTime.of(2026, 11, 30, 9, 30);
        assertEquals(Optional.of(Violation.IN_PAST), rules().violation(earlierToday));
    }

    @Test
    void exactlyNowIsNotInThePast() {
        assertTrue(rules().isValidSlot(NOW));
    }

    @Test
    void laterTodayIsValid() {
        assertTrue(rules().isValidSlot(LocalDateTime.of(2026, 11, 30, 10, 30)));
    }

    // ---------- more boundaries ----------

    static Stream<Arguments> hoursAndAlignment() {
        return Stream.of(
                Arguments.of(LocalTime.of(8, 30), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.of(8, 59), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.of(9, 0), Optional.empty()),
                Arguments.of(LocalTime.of(9, 1), Optional.of(Violation.NOT_ALIGNED)),
                Arguments.of(LocalTime.of(9, 29), Optional.of(Violation.NOT_ALIGNED)),
                Arguments.of(LocalTime.of(9, 30), Optional.empty()),
                Arguments.of(LocalTime.of(12, 0), Optional.empty()),
                Arguments.of(LocalTime.of(15, 0), Optional.empty()),
                Arguments.of(LocalTime.of(15, 30), Optional.empty()),
                Arguments.of(LocalTime.of(15, 45), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.of(15, 59), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.of(16, 0), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.of(16, 30), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.of(23, 30), Optional.of(Violation.OUTSIDE_HOURS)),
                Arguments.of(LocalTime.MIDNIGHT, Optional.of(Violation.OUTSIDE_HOURS)));
    }

    @ParameterizedTest(name = "Tuesday {0}")
    @MethodSource("hoursAndAlignment")
    void violationOnATuesday(LocalTime time, Optional<Violation> expected) {
        assertEquals(expected, rules().violation(LocalDateTime.of(2026, 12, 1, time.getHour(), time.getMinute())));
    }

    @Test
    void secondsMakeASlotNotAligned() {
        assertEquals(Optional.of(Violation.NOT_ALIGNED), rules().violation(LocalDateTime.of(2026, 12, 1, 9, 0, 30)));
        assertEquals(Optional.of(Violation.NOT_ALIGNED), rules().violation(LocalDateTime.of(2026, 12, 1, 9, 0, 0, 1)));
    }

    @Test
    void violationsAreReportedInDocumentedOrder() {
        // Saturday, outside hours, unaligned and (nearly) past: working day is checked first.
        assertEquals(Optional.of(Violation.NOT_WORKING_DAY), rules().violation(LocalDateTime.of(2026, 11, 28, 8, 15)));
        // Weekday, outside hours and unaligned: hours are checked before alignment.
        assertEquals(Optional.of(Violation.OUTSIDE_HOURS), rules().violation(at(1, 8, 15)));
        // Weekday, aligned, but past: only the past rule fires.
        assertEquals(Optional.of(Violation.IN_PAST), rules().violation(LocalDateTime.of(2026, 11, 27, 9, 0)));
        // Weekday, unaligned and past: alignment is checked before the past.
        assertEquals(Optional.of(Violation.NOT_ALIGNED), rules().violation(LocalDateTime.of(2026, 11, 27, 9, 15)));
    }

    @Test
    void isWorkingDayFollowsTheWeekdayConfig() {
        SlotRules rules = rules();
        assertTrue(rules.isWorkingDay(LocalDate.of(2026, 11, 30)));
        assertTrue(rules.isWorkingDay(LocalDate.of(2026, 12, 4)));
        assertFalse(rules.isWorkingDay(LocalDate.of(2026, 12, 5)));
        assertFalse(rules.isWorkingDay(LocalDate.of(2026, 12, 6)));
    }

    // ---------- clock and time zone ----------

    @Test
    void nowIsReadFromTheClockInItsOwnZone() {
        // 11:00 in Karachi is 06:00 UTC. A clock fixed to that instant but zoned in Karachi must see 11:00.
        SlotRules rules = SlotRules.withDefaults(clockAt(LocalDateTime.of(2026, 12, 1, 11, 0)));
        assertEquals(Optional.of(Violation.IN_PAST), rules.violation(at(1, 10, 30)));
        assertTrue(rules.isValidSlot(at(1, 11, 0)));
    }

    @Test
    void movingTheClockForwardMakesEarlierSlotsPast() {
        SlotRules morning = SlotRules.withDefaults(clockAt(LocalDateTime.of(2026, 12, 1, 8, 0)));
        SlotRules afternoon = SlotRules.withDefaults(clockAt(LocalDateTime.of(2026, 12, 1, 14, 0)));
        assertTrue(morning.isValidSlot(at(1, 9, 0)));
        assertFalse(afternoon.isValidSlot(at(1, 9, 0)));
    }

    // ---------- slotsForDay ----------

    @Test
    void futureWorkingDayHasFourteenSlots() {
        List<LocalDateTime> slots = rules().slotsForDay(LocalDate.of(2026, 12, 1));
        assertEquals(14, slots.size());
        assertEquals(at(1, 9, 0), slots.get(0));
        assertEquals(at(1, 15, 30), slots.get(13));
        for (int i = 1; i < slots.size(); i++) {
            assertEquals(slots.get(i - 1).plusMinutes(30), slots.get(i), "spacing at " + i);
        }
    }

    @Test
    void everyListedSlotIsValid() {
        SlotRules rules = rules();
        for (LocalDateTime slot : rules.slotsForDay(LocalDate.of(2026, 12, 1))) {
            assertTrue(rules.isValidSlot(slot), slot.toString());
        }
    }

    @Test
    void todayOnlyListsSlotsFromNowOnwards() {
        List<LocalDateTime> slots = rules().slotsForDay(LocalDate.of(2026, 11, 30));
        assertEquals(12, slots.size());
        assertEquals(LocalDateTime.of(2026, 11, 30, 10, 0), slots.get(0));
        assertEquals(LocalDateTime.of(2026, 11, 30, 15, 30), slots.get(11));
    }

    @Test
    void afterClosingTimeTodayHasNoSlots() {
        SlotRules evening = SlotRules.withDefaults(clockAt(LocalDateTime.of(2026, 11, 30, 17, 0)));
        assertEquals(List.of(), evening.slotsForDay(LocalDate.of(2026, 11, 30)));
    }

    @Test
    void pastDayHasNoSlots() {
        assertEquals(List.of(), rules().slotsForDay(LocalDate.of(2026, 11, 27)));
    }

    @Test
    void weekendHasNoSlots() {
        assertEquals(List.of(), rules().slotsForDay(LocalDate.of(2026, 12, 5)));
        assertEquals(List.of(), rules().slotsForDay(LocalDate.of(2026, 12, 6)));
    }

    @Test
    void slotListsAreReadOnly() {
        List<LocalDateTime> slots = rules().slotsForDay(LocalDate.of(2026, 12, 1));
        assertThrows(UnsupportedOperationException.class, () -> slots.add(at(1, 9, 0)));
    }

    // ---------- slotsBetween ----------

    @Test
    void slotsBetweenCountsAWholeWeek() {
        // Mon 30 Nov (12 slots left today) + Tue-Fri (4 x 14) + Sat/Sun (0) = 68
        List<LocalDateTime> slots = rules().slotsBetween(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6));
        assertEquals(68, slots.size());
        assertEquals(LocalDateTime.of(2026, 11, 30, 10, 0), slots.get(0));
        assertEquals(at(4, 15, 30), slots.get(slots.size() - 1));
    }

    @Test
    void slotsBetweenIncludesBothEndDates() {
        List<LocalDateTime> slots = rules().slotsBetween(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 2));
        assertEquals(28, slots.size());
        assertEquals(at(1, 9, 0), slots.get(0));
        assertEquals(at(2, 15, 30), slots.get(27));
    }

    @Test
    void slotsBetweenIsSortedEarliestFirst() {
        List<LocalDateTime> slots = rules().slotsBetween(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 8));
        for (int i = 1; i < slots.size(); i++) {
            assertTrue(slots.get(i - 1).isBefore(slots.get(i)), "order at " + i);
        }
    }

    @Test
    void slotsBetweenSingleDayEqualsSlotsForDay() {
        LocalDate day = LocalDate.of(2026, 12, 3);
        assertEquals(rules().slotsForDay(day), rules().slotsBetween(day, day));
    }

    @Test
    void slotsBetweenWeekendOnlyIsEmpty() {
        assertEquals(List.of(), rules().slotsBetween(LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 6)));
    }

    @Test
    void slotsBetweenRejectsReversedRange() {
        assertThrows(IllegalArgumentException.class,
                () -> rules().slotsBetween(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 1)));
    }

    // ---------- custom configuration ----------

    @Test
    void customConfigurationIsHonoured() {
        SlotRules custom = new SlotRules(clockAt(NOW), LocalTime.of(10, 0), LocalTime.of(12, 0), 60,
                EnumSet.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY));
        assertTrue(custom.isValidSlot(at(1, 10, 0)));
        assertTrue(custom.isValidSlot(at(1, 11, 0)));
        assertEquals(Optional.of(Violation.OUTSIDE_HOURS), custom.violation(at(1, 12, 0)));
        assertEquals(Optional.of(Violation.NOT_ALIGNED), custom.violation(at(1, 10, 30)));
        assertEquals(Optional.of(Violation.NOT_WORKING_DAY), custom.violation(at(4, 10, 0)));
        assertEquals(List.of(at(1, 10, 0), at(1, 11, 0)), custom.slotsForDay(LocalDate.of(2026, 12, 1)));
    }

    @Test
    void workingDaysAreCopiedDefensively() {
        Set<DayOfWeek> days = EnumSet.of(DayOfWeek.MONDAY);
        SlotRules custom = new SlotRules(clockAt(NOW), LocalTime.of(9, 0), LocalTime.of(16, 0), 30, days);
        days.add(DayOfWeek.SATURDAY);
        assertFalse(custom.isWorkingDay(LocalDate.of(2026, 12, 5)));
    }

    // ---------- constructor validation ----------

    @Test
    void constructorRejectsBadConfiguration() {
        Clock clock = clockAt(NOW);
        Set<DayOfWeek> weekdays = SlotRules.DEFAULT_WORKING_DAYS;
        LocalTime nine = LocalTime.of(9, 0);
        LocalTime four = LocalTime.of(16, 0);
        assertThrows(NullPointerException.class, () -> new SlotRules(null, nine, four, 30, weekdays));
        assertThrows(NullPointerException.class, () -> new SlotRules(clock, null, four, 30, weekdays));
        assertThrows(NullPointerException.class, () -> new SlotRules(clock, nine, null, 30, weekdays));
        assertThrows(NullPointerException.class, () -> new SlotRules(clock, nine, four, 30, null));
        assertThrows(IllegalArgumentException.class, () -> new SlotRules(clock, nine, four, 0, weekdays));
        assertThrows(IllegalArgumentException.class, () -> new SlotRules(clock, nine, four, -30, weekdays));
        assertThrows(IllegalArgumentException.class, () -> new SlotRules(clock, four, nine, 30, weekdays));
        assertThrows(IllegalArgumentException.class, () -> new SlotRules(clock, nine, nine, 30, weekdays));
        assertThrows(IllegalArgumentException.class, () -> new SlotRules(clock, nine, four, 45, weekdays));
        assertThrows(IllegalArgumentException.class, () -> new SlotRules(clock, nine, four, 30, Set.of()));
        assertThrows(IllegalArgumentException.class,
                () -> new SlotRules(clock, LocalTime.of(9, 0, 30), four, 30, weekdays));
    }

    @Test
    void nullArgumentsAreRejected() {
        SlotRules rules = rules();
        assertThrows(NullPointerException.class, () -> rules.violation(null));
        assertThrows(NullPointerException.class, () -> rules.isValidSlot(null));
        assertThrows(NullPointerException.class, () -> rules.isWorkingDay(null));
        assertThrows(NullPointerException.class, () -> rules.slotsForDay(null));
        assertThrows(NullPointerException.class, () -> rules.slotsBetween(null, LocalDate.of(2026, 12, 1)));
        assertThrows(NullPointerException.class, () -> rules.slotsBetween(LocalDate.of(2026, 12, 1), null));
    }
}
