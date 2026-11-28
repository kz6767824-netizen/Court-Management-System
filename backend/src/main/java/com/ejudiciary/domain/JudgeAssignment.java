package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Judge assigned to a case; endedOn == null marks the current judge. */
@Entity
@Table(name = "judge_assignment")
public class JudgeAssignment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private CourtCase courtCase;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "judge_id", nullable = false)
    private UserAccount judge;
    @Column(name = "assigned_on", nullable = false)
    private LocalDate assignedOn;
    @Column(name = "ended_on")
    private LocalDate endedOn;

    public JudgeAssignment() {
        // required by JPA
    }

    public Long getId() {
        return id;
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
    public LocalDate getAssignedOn() {
        return assignedOn;
    }
    public void setAssignedOn(LocalDate assignedOn) {
        this.assignedOn = assignedOn;
    }
    public LocalDate getEndedOn() {
        return endedOn;
    }
    public void setEndedOn(LocalDate endedOn) {
        this.endedOn = endedOn;
    }
}
