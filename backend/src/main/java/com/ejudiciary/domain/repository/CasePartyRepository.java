package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.CaseParty;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CasePartyRepository extends JpaRepository<CaseParty, Long> {

    List<CaseParty> findByCourtCaseId(Long caseId);

    boolean existsByCourtCaseIdAndLitigantId(Long caseId, Long litigantId);

    /** UC-12: true when the litigant is a party in any case. */
    boolean existsByLitigantId(Long litigantId);
}
