package com.ejudiciary.common;

import com.ejudiciary.domain.NumberSequence;
import com.ejudiciary.domain.NumberSequenceId;
import com.ejudiciary.domain.repository.NumberSequenceRepository;

import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Creates the counter row the first time a prefix is used in a year. It runs in its own transaction
 * so that two requests racing to create the same row cannot break the caller's transaction:
 * the loser just gets a duplicate-key error that NumberGenerator ignores.
 * Used only by NumberGenerator.
 */
@Component
public class NumberSequenceInitializer {

    private final NumberSequenceRepository sequences;

    public NumberSequenceInitializer(NumberSequenceRepository sequences) {
        this.sequences = sequences;
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void createIfMissing(String prefix, int year) {
        NumberSequenceId id = new NumberSequenceId(prefix, year);
        if (!sequences.existsById(id)) {
            sequences.saveAndFlush(new NumberSequence(id, 0));
        }
    }
}
