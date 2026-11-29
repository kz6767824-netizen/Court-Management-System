package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.LegalRepresentation;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface LegalRepresentationRepository extends JpaRepository<LegalRepresentation, Long> {

    /** Current counsel of one party (endsOn is null). */
    Optional<LegalRepresentation> findByCasePartyIdAndEndsOnIsNull(Long casePartyId);

    @Query("select lr from LegalRepresentation lr where lr.caseParty.courtCase.id = :caseId")
    List<LegalRepresentation> findAllByCaseId(@Param("caseId") Long caseId);

    @Query("select lr from LegalRepresentation lr where lr.caseParty.courtCase.id = :caseId and lr.endsOn is null")
    List<LegalRepresentation> findCurrentByCaseId(@Param("caseId") Long caseId);

    /** UC-12: true while the lawyer is the current counsel of any party. */
    boolean existsByLawyerIdAndEndsOnIsNull(Long lawyerId);
}
