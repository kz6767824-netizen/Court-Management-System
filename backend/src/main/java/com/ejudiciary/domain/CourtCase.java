package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** A registered case (class diagram: CourtCase). */
@Entity
@Table(name = "court_case")
public class CourtCase {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "case_number", nullable = false)
    private String caseNumber;
    @Column(name = "case_type", nullable = false)
    private String caseType;
    @Column(name = "title", nullable = false)
    private String title;
    @Column(name = "description")
    private String description;
    @Column(name = "filing_date", nullable = false)
    private LocalDate filingDate;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "current_status", nullable = false)
    private CaseStatus currentStatus;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "registered_by", nullable = false)
    private UserAccount registeredBy;

    public CourtCase() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }
    public String getCaseNumber() {
        return caseNumber;
    }
    public void setCaseNumber(String caseNumber) {
        this.caseNumber = caseNumber;
    }
    public String getCaseType() {
        return caseType;
    }
    public void setCaseType(String caseType) {
        this.caseType = caseType;
    }
    public String getTitle() {
        return title;
    }
    public void setTitle(String title) {
        this.title = title;
    }
    public String getDescription() {
        return description;
    }
    public void setDescription(String description) {
        this.description = description;
    }
    public LocalDate getFilingDate() {
        return filingDate;
    }
    public void setFilingDate(LocalDate filingDate) {
        this.filingDate = filingDate;
    }
    public CaseStatus getCurrentStatus() {
        return currentStatus;
    }
    public void setCurrentStatus(CaseStatus currentStatus) {
        this.currentStatus = currentStatus;
    }
    public UserAccount getRegisteredBy() {
        return registeredBy;
    }
    public void setRegisteredBy(UserAccount registeredBy) {
        this.registeredBy = registeredBy;
    }
}
