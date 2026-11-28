package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.CourtCase;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CourtCaseRepository extends JpaRepository<CourtCase, Long> {

    Optional<CourtCase> findByCaseNumber(String caseNumber);

    boolean existsByCaseNumber(String caseNumber);
}
