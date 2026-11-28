package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.LawyerProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LawyerProfileRepository extends JpaRepository<LawyerProfile, Long> {

    boolean existsByBarNumber(String barNumber);
}
