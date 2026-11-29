package com.ejudiciary.domain;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

/** Counter behind server-generated numbers such as CASE-2026-0001 (V2__number_sequence.sql). */
@Entity
@Table(name = "number_sequence")
public class NumberSequence {

    @EmbeddedId
    private NumberSequenceId id;

    @Column(name = "last_number", nullable = false)
    private int lastNumber;

    protected NumberSequence() {
        // required by JPA
    }

    public NumberSequence(NumberSequenceId id, int lastNumber) {
        this.id = id;
        this.lastNumber = lastNumber;
    }

    public NumberSequenceId getId() {
        return id;
    }

    public int getLastNumber() {
        return lastNumber;
    }

    public void setLastNumber(int lastNumber) {
        this.lastNumber = lastNumber;
    }
}
