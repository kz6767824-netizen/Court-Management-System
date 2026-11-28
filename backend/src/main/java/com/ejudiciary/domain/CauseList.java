package com.ejudiciary.domain;

import jakarta.persistence.*;
import java.time.LocalDate;
import java.time.LocalDateTime;

/** Daily cause list; published == false means preview only. */
@Entity
@Table(name = "cause_list")
public class CauseList {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;
    @Column(name = "list_number", nullable = false)
    private String listNumber;
    @Column(name = "hearing_date", nullable = false)
    private LocalDate hearingDate;
    @Column(name = "generated_at", nullable = false)
    private LocalDateTime generatedAt;
    @Column(name = "published", nullable = false)
    private boolean published;

    public CauseList() {
        // required by JPA
    }

    public Long getId() {
        return id;
    }
    public String getListNumber() {
        return listNumber;
    }
    public void setListNumber(String listNumber) {
        this.listNumber = listNumber;
    }
    public LocalDate getHearingDate() {
        return hearingDate;
    }
    public void setHearingDate(LocalDate hearingDate) {
        this.hearingDate = hearingDate;
    }
    public LocalDateTime getGeneratedAt() {
        return generatedAt;
    }
    public void setGeneratedAt(LocalDateTime generatedAt) {
        this.generatedAt = generatedAt;
    }
    public boolean isPublished() {
        return published;
    }
    public void setPublished(boolean published) {
        this.published = published;
    }
}
