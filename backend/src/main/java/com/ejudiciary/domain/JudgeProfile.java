package com.ejudiciary.domain;

import jakarta.persistence.*;

/** Role-specific data for JUDGE users; user_id is both PK and FK to user_account. */
@Entity
@Table(name = "judge_profile")
public class JudgeProfile {

    @Id
    @Column(name = "user_id")
    private Long userId;
    @Column(name = "judge_number", nullable = false)
    private String judgeNumber;
    @Column(name = "designation")
    private String designation;
    @Column(name = "courtroom_no")
    private String courtroomNo;

    public JudgeProfile() {
        // required by JPA
    }

    public Long getUserId() {
        return userId;
    }
    public void setUserId(Long userId) {
        this.userId = userId;
    }
    public String getJudgeNumber() {
        return judgeNumber;
    }
    public void setJudgeNumber(String judgeNumber) {
        this.judgeNumber = judgeNumber;
    }
    public String getDesignation() {
        return designation;
    }
    public void setDesignation(String designation) {
        this.designation = designation;
    }
    public String getCourtroomNo() {
        return courtroomNo;
    }
    public void setCourtroomNo(String courtroomNo) {
        this.courtroomNo = courtroomNo;
    }
}
