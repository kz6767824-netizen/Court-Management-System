package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Result recorded for a hearing (one per hearing). */
@Entity
@Table(name = "hearing_outcome")
public class HearingOutcome {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "hearing_id", nullable = false)
    private Hearing hearing;
    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;
    @Column(name = "outcome_type", nullable = false)
    private String outcomeType;
    @Column(name = "details")
    private String details;

    public HearingOutcome() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }
    public Hearing getHearing() {
        return hearing;
    }
    public void setHearing(Hearing hearing) {
        this.hearing = hearing;
    }
    public LocalDateTime getRecordedAt() {
        return recordedAt;
    }
    public void setRecordedAt(LocalDateTime recordedAt) {
        this.recordedAt = recordedAt;
    }
    public String getOutcomeType() {
        return outcomeType;
    }
    public void setOutcomeType(String outcomeType) {
        this.outcomeType = outcomeType;
    }
    public String getDetails() {
        return details;
    }
    public void setDetails(String details) {
        this.details = details;
    }
}
