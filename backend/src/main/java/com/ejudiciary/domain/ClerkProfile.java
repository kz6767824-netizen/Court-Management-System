package com.ejudiciary.domain;

import jakarta.persistence.*;

/** Role-specific data for CLERK users; user_id is both PK and FK to user_account. */
@Entity
@Table(name = "clerk_profile")
public class ClerkProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "employee_id", nullable = false)
    private String employeeId;

    public ClerkProfile() {
        // required by JPA
    }

    public Long getUserId() {
        return userId;
    }
    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public String getEmployeeId() {
        return employeeId;
    }
    public void setEmployeeId(String employeeId) {
        this.employeeId = employeeId;
    }
}
