package com.ejudiciary.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;

import com.ejudiciary.domain.NumberSequence;
import com.ejudiciary.domain.NumberSequenceId;
import com.ejudiciary.domain.repository.NumberSequenceRepository;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

/**
 * Format, sequencing and year rollover. Each test uses its own prefix and runs in a transaction that is
 * rolled back, so the counters are not consumed and tests do not affect each other.
 * (Concurrency is in NumberGeneratorConcurrencyTest.)
 */
@SpringBootTest
@ActiveProfiles("test")
@Transactional
class NumberGeneratorTest {

    private static final ZoneId KARACHI = ZoneId.of("Asia/Karachi");

    @Autowired NumberGenerator generator;
    @Autowired NumberSequenceRepository sequences;
    @Autowired NumberSequenceInitializer initializer;
    @Autowired Clock clock;

    @Test
    void twoSequentialCallsGiveConsecutiveNumbers() {
        int year = LocalDate.now(clock).getYear();

        assertThat(generator.next("SEQ")).isEqualTo("SEQ-" + year + "-0001");
        assertThat(generator.next("SEQ")).isEqualTo("SEQ-" + year + "-0002");
    }

    @Test
    void eachPrefixHasItsOwnCounter() {
        int year = LocalDate.now(clock).getYear();

        assertThat(generator.next("AAA")).isEqualTo("AAA-" + year + "-0001");
        assertThat(generator.next("BBB")).isEqualTo("BBB-" + year + "-0001");
        assertThat(generator.next("AAA")).isEqualTo("AAA-" + year + "-0002");
    }

    @Test
    void theCounterRestartsAtOneInANewYear() {
        NumberGenerator lastDayOf2026 = generatorAt("2026-12-31T10:00:00Z");
        NumberGenerator firstDayOf2027 = generatorAt("2027-01-01T10:00:00Z");

        assertThat(lastDayOf2026.next("YR")).isEqualTo("YR-2026-0001");
        assertThat(lastDayOf2026.next("YR")).isEqualTo("YR-2026-0002");
        assertThat(firstDayOf2027.next("YR")).isEqualTo("YR-2027-0001");
        assertThat(lastDayOf2026.next("YR")).isEqualTo("YR-2026-0003");     // 2026 is unaffected
    }

    @Test
    void theYearFollowsTheApplicationTimezoneNotUtc() {
        // 2026-12-31 20:00 UTC is already 2027-01-01 01:00 in Karachi (UTC+5)
        assertThat(generatorAt("2026-12-31T20:00:00Z").next("TZ")).isEqualTo("TZ-2027-0001");
    }

    @Test
    void numbersStayFourDigitsWideAndGrowPastNineThousandNineHundredNinetyNine() {
        int year = LocalDate.now(clock).getYear();
        sequences.saveAndFlush(new NumberSequence(new NumberSequenceId("BIG", year), 9999));

        assertThat(generator.next("BIG")).isEqualTo("BIG-" + year + "-10000");
    }

    @Test
    void invalidPrefixesAreRejected() {
        for (String bad : new String[] {null, "", " ", "case", "1ABC", "A-B", "TOOLONGPREFIX"}) {
            assertThatThrownBy(() -> generator.next(bad))
                    .as("prefix %s", bad)
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    private NumberGenerator generatorAt(String instant) {
        return new NumberGenerator(sequences, initializer, Clock.fixed(Instant.parse(instant), KARACHI));
    }
}
