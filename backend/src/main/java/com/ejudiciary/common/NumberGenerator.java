package com.ejudiciary.common;

import java.time.Clock;
import java.time.LocalDate;
import java.util.Locale;
import java.util.regex.Pattern;

import com.ejudiciary.domain.NumberSequence;
import com.ejudiciary.domain.NumberSequenceId;
import com.ejudiciary.domain.repository.NumberSequenceRepository;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Server-generated, sequential-per-year identifiers (ARCHITECTURE.md section 5):
 * next("CASE") gives CASE-2026-0001, CASE-2026-0002, ...; next("HRG") gives HRG-2026-0001; next("CL") likewise.
 * The year comes from the application Clock and the count restarts at 0001 each year.
 *
 * Thread-safe across requests and servers: the counter row is read with a pessimistic lock
 * (SELECT ... FOR UPDATE), so concurrent callers queue up and each gets a distinct number.
 * next(...) joins the caller's transaction, so if the caller rolls back the number is not used up
 * (no gaps), and concurrent callers wait until the lock holder's transaction ends.
 */
@Component
public class NumberGenerator {

    /** Prefix = 1-10 capital letters/digits starting with a letter (number_sequence.seq_prefix is VARCHAR(10)). */
    private static final Pattern PREFIX = Pattern.compile("[A-Z][A-Z0-9]{0,9}");

    private final NumberSequenceRepository sequences;
    private final NumberSequenceInitializer initializer;
    private final Clock clock;

    public NumberGenerator(NumberSequenceRepository sequences, NumberSequenceInitializer initializer, Clock clock) {
        this.sequences = sequences;
        this.initializer = initializer;
        this.clock = clock;
    }

    @Transactional
    public String next(String prefix) {
        if (prefix == null || !PREFIX.matcher(prefix).matches()) {
            throw new IllegalArgumentException(
                    "Prefix must be 1-10 capital letters or digits and start with a letter: " + prefix);
        }
        int year = LocalDate.now(clock).getYear();

        if (!sequences.existsById(new NumberSequenceId(prefix, year))) {
            try {
                initializer.createIfMissing(prefix, year);
            } catch (DataIntegrityViolationException alreadyCreatedByAnotherRequest) {
                // fine: the row exists now, and the locked read below finds it
            }
        }

        NumberSequence sequence = sequences.findForUpdate(prefix, year)
                .orElseThrow(() -> new IllegalStateException("Number sequence missing for " + prefix + "-" + year));
        int value = sequence.getLastNumber() + 1;
        sequence.setLastNumber(value);
        return String.format(Locale.ROOT, "%s-%d-%04d", prefix, year, value);
    }
}
