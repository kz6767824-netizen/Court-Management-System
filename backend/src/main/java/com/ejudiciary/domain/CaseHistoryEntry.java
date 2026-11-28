package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDateTime;
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** Append-only audit log entry. Immutable: no setters, and its repository has no delete. */
@Entity
@Immutable
@Table(name = "case_history_entry")
public class CaseHistoryEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "case_id", nullable = false)
    private CourtCase courtCase;
    @Column(name = "occurred_at", nullable = false)
    private LocalDateTime occurredAt;
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "event_type", nullable = false)
    private HistoryEventType eventType;
    @Column(name = "description", nullable = false)
    private String description;
    @Column(name = "resulting_status")
    private String resultingStatus;
    @ManyToOne(fetch = FetchType.LAZY, optional = true)
    @JoinColumn(name = "performed_by")
    private UserAccount performedBy;

    protected CaseHistoryEntry() {
        // required by JPA
    }

    public CaseHistoryEntry(CourtCase courtCase, LocalDateTime occurredAt, HistoryEventType eventType, String description, String resultingStatus, UserAccount performedBy) {
        this.courtCase = courtCase;
        this.occurredAt = occurredAt;
        this.eventType = eventType;
        this.description = description;
        this.resultingStatus = resultingStatus;
        this.performedBy = performedBy;
    }

    public Long getId() {
        return id;
    }
    public CourtCase getCourtCase() {
        return courtCase;
    }
    public LocalDateTime getOccurredAt() {
        return occurredAt;
    }
    public HistoryEventType getEventType() {
        return eventType;
    }
    public String getDescription() {
        return description;
    }
    public String getResultingStatus() {
        return resultingStatus;
    }
    public UserAccount getPerformedBy() {
        return performedBy;
    }
}
