package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.AdminProfile;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AdminProfileRepository extends JpaRepository<AdminProfile, Long> {

    boolean existsByAdminId(String adminId);
}
