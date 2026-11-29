package com.ejudiciary.domain;

import java.io.Serializable;
import java.util.Objects;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/** Composite key of number_sequence: one counter per prefix per year. */
@Embeddable
public class NumberSequenceId implements Serializable {

    private static final long serialVersionUID = 1L;

    @Column(name = "seq_prefix", nullable = false)
    private String seqPrefix;

    @Column(name = "seq_year", nullable = false)
    private int seqYear;

    protected NumberSequenceId() {
        // required by JPA
    }

    public NumberSequenceId(String seqPrefix, int seqYear) {
        this.seqPrefix = seqPrefix;
        this.seqYear = seqYear;
    }

    public String getSeqPrefix() {
        return seqPrefix;
    }

    public int getSeqYear() {
        return seqYear;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof NumberSequenceId that)) {
            return false;
        }
        return seqYear == that.seqYear && Objects.equals(seqPrefix, that.seqPrefix);
    }

    @Override
    public int hashCode() {
        return Objects.hash(seqPrefix, seqYear);
    }
}
