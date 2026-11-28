package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.ClerkProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ClerkProfileRepository extends JpaRepository<ClerkProfile, Long> {

    boolean existsByEmployeeId(String employeeId);
}
