package com.ejudiciary.common.rules;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * Hearing slot rules (ARCHITECTURE.md section 5), pure Java, no Spring.
 * Defaults: 30-minute slots, 09:00-16:00, Monday-Friday, time zone Asia/Karachi, not in the past.
 * Every value can be supplied through the constructor so it can be bound to application.yml later.
 *
 * A slot is identified by its start time. With the defaults the first slot starts at 09:00
 * and the last one at 15:30 (it ends at 16:00), so 16:00 is not a valid start.
 * "Now" always comes from the injected {@link Clock}, which keeps the rules testable.
 *
 * Double-booking is NOT checked here: it needs the database (service check plus the unique constraint).
 */
public final class SlotRules {

    /** Why a requested slot start was rejected (UC-06 / UC-07 validation). */
    public enum Violation {
        NOT_WORKING_DAY,
        OUTSIDE_HOURS,
        NOT_ALIGNED,
        IN_PAST
    }

    public static final ZoneId DEFAULT_ZONE = ZoneId.of("Asia/Karachi");
    public static final LocalTime DEFAULT_DAY_START = LocalTime.of(9, 0);
    public static final LocalTime DEFAULT_DAY_END = LocalTime.of(16, 0);
    public static final int DEFAULT_SLOT_MINUTES = 30;
    public static final Set<DayOfWeek> DEFAULT_WORKING_DAYS =
            Collections.unmodifiableSet(EnumSet.range(DayOfWeek.MONDAY, DayOfWeek.FRIDAY));

    private final Clock clock;
    private final int startMinute;
    private final int endMinute;
    private final int slotMinutes;
    private final Set<DayOfWeek> workingDays;

    /**
     * @param clock       source of "now" (its zone decides what "today" means)
     * @param dayStart    first slot start, whole minutes
     * @param dayEnd      end of the last slot, whole minutes, after {@code dayStart}
     * @param slotMinutes slot length in minutes, must divide the working window exactly
     * @param workingDays days on which hearings can be held, not empty
     */
    public SlotRules(Clock clock, LocalTime dayStart, LocalTime dayEnd, int slotMinutes, Set<DayOfWeek> workingDays) {
        this.clock = Objects.requireNonNull(clock, "clock");
        Objects.requireNonNull(dayStart, "dayStart");
        Objects.requireNonNull(dayEnd, "dayEnd");
        Objects.requireNonNull(workingDays, "workingDays");
        if (dayStart.getSecond() != 0 || dayStart.getNano() != 0
                || dayEnd.getSecond() != 0 || dayEnd.getNano() != 0) {
            throw new IllegalArgumentException("dayStart and dayEnd must be whole minutes");
        }
        if (!dayStart.isBefore(dayEnd)) {
            throw new IllegalArgumentException("dayStart must be before dayEnd");
        }
        if (slotMinutes <= 0) {
            throw new IllegalArgumentException("slotMinutes must be positive");
        }
        int start = dayStart.toSecondOfDay() / 60;
        int end = dayEnd.toSecondOfDay() / 60;
        if ((end - start) % slotMinutes != 0) {
            throw new IllegalArgumentException("slotMinutes must divide the working window exactly");
        }
        if (workingDays.isEmpty()) {
            throw new IllegalArgumentException("workingDays must not be empty");
        }
        this.startMinute = start;
        this.endMinute = end;
        this.slotMinutes = slotMinutes;
        this.workingDays = Collections.unmodifiableSet(EnumSet.copyOf(workingDays));
    }

    /** The contract defaults (section 5) with the given clock. */
    public static SlotRules withDefaults(Clock clock) {
        return new SlotRules(clock, DEFAULT_DAY_START, DEFAULT_DAY_END, DEFAULT_SLOT_MINUTES, DEFAULT_WORKING_DAYS);
    }

    /** A clock fixed to the default zone (Asia/Karachi) that follows the system time. */
    public static Clock defaultClock() {
        return Clock.system(DEFAULT_ZONE);
    }

    /** True if hearings are held on this date's weekday. */
    public boolean isWorkingDay(LocalDate date) {
        Objects.requireNonNull(date, "date");
        return workingDays.contains(date.getDayOfWeek());
    }

    /**
     * UC-06 / UC-07: the first rule a requested slot start breaks, or empty if it is valid.
     * Checks run in this order: working day, opening hours, slot alignment, not in the past.
     */
    public Optional<Violation> violation(LocalDateTime slotStart) {
        Objects.requireNonNull(slotStart, "slotStart");
        if (!workingDays.contains(slotStart.getDayOfWeek())) {
            return Optional.of(Violation.NOT_WORKING_DAY);
        }
        int minuteOfDay = slotStart.getHour() * 60 + slotStart.getMinute();
        if (minuteOfDay < startMinute || minuteOfDay > endMinute - slotMinutes) {
            return Optional.of(Violation.OUTSIDE_HOURS);
        }
        boolean hasSeconds = slotStart.getSecond() != 0 || slotStart.getNano() != 0;
        if (hasSeconds || (minuteOfDay - startMinute) % slotMinutes != 0) {
            return Optional.of(Violation.NOT_ALIGNED);
        }
        if (slotStart.isBefore(LocalDateTime.now(clock))) {
            return Optional.of(Violation.IN_PAST);
        }
        return Optional.empty();
    }

    /** UC-06 / UC-07: true if {@code slotStart} breaks none of the slot rules. */
    public boolean isValidSlot(LocalDateTime slotStart) {
        return violation(slotStart).isEmpty();
    }

    /** UC-06 available slots for one day, earliest first. Slots that already started are left out. */
    public List<LocalDateTime> slotsForDay(LocalDate date) {
        Objects.requireNonNull(date, "date");
        if (!isWorkingDay(date)) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now(clock);
        List<LocalDateTime> slots = new ArrayList<>();
        for (int minute = startMinute; minute <= endMinute - slotMinutes; minute += slotMinutes) {
            LocalDateTime slot = date.atTime(minute / 60, minute % 60);
            if (!slot.isBefore(now)) {
                slots.add(slot);
            }
        }
        return Collections.unmodifiableList(slots);
    }

    /** UC-06 available slots from {@code from} to {@code to}, both dates included, earliest first. */
    public List<LocalDateTime> slotsBetween(LocalDate from, LocalDate to) {
        Objects.requireNonNull(from, "from");
        Objects.requireNonNull(to, "to");
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from must not be after to");
        }
        List<LocalDateTime> slots = new ArrayList<>();
        for (LocalDate day = from; !day.isAfter(to); day = day.plusDays(1)) {
            slots.addAll(slotsForDay(day));
        }
        return Collections.unmodifiableList(slots);
    }
}
