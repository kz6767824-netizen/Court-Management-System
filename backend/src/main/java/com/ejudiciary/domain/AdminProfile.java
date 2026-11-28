package com.ejudiciary.domain;

import jakarta.persistence.*;

/** Role-specific data for ADMIN users; user_id is both PK and FK to user_account. */
@Entity
@Table(name = "admin_profile")
public class AdminProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "admin_id", nullable = false)
    private String adminId;

    public AdminProfile() {
        // required by JPA
    }

    public Long getUserId() {
        return userId;
    }
    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public String getAdminId() {
        return adminId;
    }
    public void setAdminId(String adminId) {
        this.adminId = adminId;
    }
}
