package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.JudgeProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JudgeProfileRepository extends JpaRepository<JudgeProfile, Long> {

    boolean existsByJudgeNumber(String judgeNumber);
}
