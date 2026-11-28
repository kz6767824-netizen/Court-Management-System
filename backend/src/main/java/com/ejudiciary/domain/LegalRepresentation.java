package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDate;

/** Lawyer representing a case party; endsOn == null marks the current counsel. */
@Entity
@Table(name = "legal_representation")
public class LegalRepresentation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_party_id", nullable = false)
    private CaseParty caseParty;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "lawyer_id", nullable = false)
    private UserAccount lawyer;
    @Column(name = "starts_on", nullable = false)
    private LocalDate startsOn;
    @Column(name = "ends_on")
    private LocalDate endsOn;

    public LegalRepresentation() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }
    public CaseParty getCaseParty() {
        return caseParty;
    }
    public void setCaseParty(CaseParty caseParty) {
        this.caseParty = caseParty;
    }
    public UserAccount getLawyer() {
        return lawyer;
    }
    public void setLawyer(UserAccount lawyer) {
        this.lawyer = lawyer;
    }
    public LocalDate getStartsOn() {
        return startsOn;
    }
    public void setStartsOn(LocalDate startsOn) {
        this.startsOn = startsOn;
    }
    public LocalDate getEndsOn() {
        return endsOn;
    }
    public void setEndsOn(LocalDate endsOn) {
        this.endsOn = endsOn;
    }
}
