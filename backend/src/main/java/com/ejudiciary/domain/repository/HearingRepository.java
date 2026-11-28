package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HearingRepository extends JpaRepository<Hearing, Long> {

    Optional<Hearing> findByHearingNumber(String hearingNumber);

    List<Hearing> findByCourtCaseIdOrderByScheduledAtAscIdAsc(Long caseId);

    /** Double-booking check (service rule); the DB unique constraint is the last line of defence. */
    boolean existsByJudgeIdAndScheduledAtAndStatusIn(Long judgeId, LocalDateTime scheduledAt, Collection<HearingStatus> statuses);

    /** A judge's hearings in a window, used to compute free slots. */
    List<Hearing> findByJudgeIdAndScheduledAtBetweenAndStatusIn(Long judgeId, LocalDateTime from, LocalDateTime to, Collection<HearingStatus> statuses);

    /** Hearings awaiting a judge's approval. */
    List<Hearing> findByJudgeIdAndStatusOrderByScheduledAtAsc(Long judgeId, HearingStatus status);

    /** Cause list source: hearings of one status inside a time window, in time order. */
    List<Hearing> findByScheduledAtBetweenAndStatusOrderByScheduledAtAsc(LocalDateTime from, LocalDateTime to, HearingStatus status);
}
