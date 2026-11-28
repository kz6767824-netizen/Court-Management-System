package com.ejudiciary.domain;

import jakarta.persistence.*;

/** Role-specific data for LITIGANT users; user_id is both PK and FK to user_account. */
@Entity
@Table(name = "litigant_profile")
public class LitigantProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "litigant_number", nullable = false)
    private String litigantNumber;
    @Column(name = "national_id", nullable = false)
    private String nationalId;
    @Column(name = "address")
    private String address;

    public LitigantProfile() {
        // required by JPA
    }

    public Long getUserId() {
        return userId;
    }
    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public String getLitigantNumber() {
        return litigantNumber;
    }
    public void setLitigantNumber(String litigantNumber) {
        this.litigantNumber = litigantNumber;
    }
    public String getNationalId() {
        return nationalId;
    }
    public void setNationalId(String nationalId) {
        this.nationalId = nationalId;
    }
    public String getAddress() {
        return address;
    }
    public void setAddress(String address) {
        this.address = address;
    }
}
