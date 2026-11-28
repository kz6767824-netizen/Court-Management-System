package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A hearing of a case. scheduledAt is null when ADJOURNED without a new date. */
@Entity
@Table(name = "hearing")
public class Hearing {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "hearing_number", nullable = false)
    private String hearingNumber;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private CourtCase courtCase;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judge_id", nullable = false)
    private UserAccount judge;
    @Column(name = "scheduled_at")
    private LocalDateTime scheduledAt;
    @Column(name = "venue")
    private String venue;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "status", nullable = false)
    private HearingStatus status;

    public Hearing() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }
    public String getHearingNumber() {
        return hearingNumber;
    }
    public void setHearingNumber(String hearingNumber) {
        this.hearingNumber = hearingNumber;
    }
    public CourtCase getCourtCase() {
        return courtCase;
    }
    public void setCourtCase(CourtCase courtCase) {
        this.courtCase = courtCase;
    }
    public UserAccount getJudge() {
        return judge;
    }
    public void setJudge(UserAccount judge) {
        this.judge = judge;
    }
    public LocalDateTime getScheduledAt() {
        return scheduledAt;
    }
    public void setScheduledAt(LocalDateTime scheduledAt) {
        this.scheduledAt = scheduledAt;
    }
    public String getVenue() {
        return venue;
    }
    public void setVenue(String venue) {
        this.venue = venue;
    }
    public HearingStatus getStatus() {
        return status;
    }
    public void setStatus(HearingStatus status) {
        this.status = status;
    }
}
