package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.CauseListEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CauseListEntryRepository extends JpaRepository<CauseListEntry, Long> {

    List<CauseListEntry> findByCauseListIdOrderBySequenceNumberAsc(Long causeListId);

    /** Used when an unpublished cause list is regenerated in place (decision D3). */
    void deleteByCauseListId(Long causeListId);
}
