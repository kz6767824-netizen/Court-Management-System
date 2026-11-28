package com.ejudiciary.domain;

import jakarta.persistence.*;

/** One hearing line inside a cause list. */
@Entity
@Table(name = "cause_list_entry")
public class CauseListEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "cause_list_id", nullable = false)
    private CauseList causeList;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hearing_id", nullable = false)
    private Hearing hearing;
    @Column(name = "sequence_number", nullable = false)
    private int sequenceNumber;

    public CauseListEntry() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }
    public CauseList getCauseList() {
        return causeList;
    }
    public void setCauseList(CauseList causeList) {
        this.causeList = causeList;
    }
    public Hearing getHearing() {
        return hearing;
    }
    public void setHearing(Hearing hearing) {
        this.hearing = hearing;
    }
    public int getSequenceNumber() {
        return sequenceNumber;
    }
    public void setSequenceNumber(int sequenceNumber) {
        this.sequenceNumber = sequenceNumber;
    }
}
