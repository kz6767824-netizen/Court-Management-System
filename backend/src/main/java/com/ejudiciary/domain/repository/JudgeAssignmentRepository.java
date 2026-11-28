package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.JudgeAssignment;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface JudgeAssignmentRepository extends JpaRepository<JudgeAssignment, Long> {

    /** The current judge of a case (endedOn is null). */
    Optional<JudgeAssignment> findByCourtCaseIdAndEndedOnIsNull(Long caseId);

    List<JudgeAssignment> findByCourtCaseIdOrderByAssignedOnAscIdAsc(Long caseId);
}
