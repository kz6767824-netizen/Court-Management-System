package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.CaseHistoryEntry;
import java.util.List;
import org.springframework.data.repository.Repository;

/**
 * Append-only: deliberately extends Repository (not JpaRepository) so there is no update or delete API.
 * Write entries through CaseHistoryService only (ARCHITECTURE.md section 5).
 */
public interface CaseHistoryEntryRepository extends Repository<CaseHistoryEntry, Long> {

    CaseHistoryEntry save(CaseHistoryEntry entry);

    List<CaseHistoryEntry> findByCourtCaseIdOrderByOccurredAtAscIdAsc(Long caseId);
}
