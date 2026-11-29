package com.ejudiciary.hearing;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.EnumSet;
import java.util.Set;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.ejudiciary.common.rules.SlotRules;

/**
 * Builds the SlotRules bean from the application Clock and the optional hearing.slots.* properties
 * (ARCHITECTURE.md section 5). Without any property the contract defaults apply: 09:00-16:00, 30 minutes, Monday-Friday.
 */
@Configuration
public class HearingConfig {

    @Bean
    public SlotRules slotRules(Clock clock,
            @Value("${hearing.slots.day-start:09:00}") String dayStart,
            @Value("${hearing.slots.day-end:16:00}") String dayEnd,
            @Value("${hearing.slots.minutes:30}") int minutes,
            @Value("${hearing.slots.working-days:MONDAY,TUESDAY,WEDNESDAY,THURSDAY,FRIDAY}") String workingDays) {
        Set<DayOfWeek> days = EnumSet.noneOf(DayOfWeek.class);
        for (String d : workingDays.split(",")) {
            days.add(DayOfWeek.valueOf(d.trim().toUpperCase()));
        }
        return new SlotRules(clock, LocalTime.parse(dayStart.trim()), LocalTime.parse(dayEnd.trim()), minutes, days);
    }
}
