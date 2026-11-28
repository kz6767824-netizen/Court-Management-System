package com.ejudiciary.domain;

import jakarta.persistence.*;

/** Role-specific data for LAWYER users; user_id is both PK and FK to user_account. */
@Entity
@Table(name = "lawyer_profile")
public class LawyerProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "bar_number", nullable = false)
    private String barNumber;
    @Column(name = "contact_number")
    private String contactNumber;
    @Column(name = "chamber_address")
    private String chamberAddress;

    public LawyerProfile() {
        // required by JPA
    }

    public Long getUserId() {
        return userId;
    }
    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public String getBarNumber() {
        return barNumber;
    }
    public void setBarNumber(String barNumber) {
        this.barNumber = barNumber;
    }
    public String getContactNumber() {
        return contactNumber;
    }
    public void setContactNumber(String contactNumber) {
        this.contactNumber = contactNumber;
    }
    public String getChamberAddress() {
        return chamberAddress;
    }
    public void setChamberAddress(String chamberAddress) {
        this.chamberAddress = chamberAddress;
    }
}
