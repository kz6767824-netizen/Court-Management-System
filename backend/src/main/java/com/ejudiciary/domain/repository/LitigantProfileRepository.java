package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.LitigantProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LitigantProfileRepository extends JpaRepository<LitigantProfile, Long> {

    boolean existsByLitigantNumber(String litigantNumber);

    boolean existsByNationalId(String nationalId);
}
