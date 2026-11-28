package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.CauseList;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CauseListRepository extends JpaRepository<CauseList, Long> {

    Optional<CauseList> findByListNumber(String listNumber);

    List<CauseList> findByHearingDateOrderByGeneratedAtDescIdDesc(LocalDate hearingDate);

    /** The most recent published list for a date (what non-clerk roles may read). */
    Optional<CauseList> findFirstByHearingDateAndPublishedTrueOrderByGeneratedAtDescIdDesc(LocalDate hearingDate);
}
