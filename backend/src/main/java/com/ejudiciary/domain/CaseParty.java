package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A litigant taking part in a case as plaintiff or defendant. */
@Entity
@Table(name = "case_party")
public class CaseParty {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private CourtCase courtCase;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "litigant_id", nullable = false)
    private UserAccount litigant;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "party_role", nullable = false)
    private PartyRole partyRole;
    @Column(name = "joined_on", nullable = false)
    private LocalDate joinedOn;

    public CaseParty() {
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
    public UserAccount getLitigant() {
        return litigant;
    }
    public void setLitigant(UserAccount litigant) {
        this.litigant = litigant;
    }
    public PartyRole getPartyRole() {
        return partyRole;
    }
    public void setPartyRole(PartyRole partyRole) {
        this.partyRole = partyRole;
    }
    public LocalDate getJoinedOn() {
        return joinedOn;
    }
    public void setJoinedOn(LocalDate joinedOn) {
        this.joinedOn = joinedOn;
    }
}
