package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.CauseListEntry;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CauseListEntryRepository extends JpaRepository<CauseListEntry, Long> {

    List<CauseListEntry> findByCauseListIdOrderBySequenceNumberAsc(Long causeListId);
}
