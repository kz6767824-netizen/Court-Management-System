package com.ejudiciary.domain.repository;

import com.ejudiciary.domain.HearingOutcome;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HearingOutcomeRepository extends JpaRepository<HearingOutcome, Long> {

    Optional<HearingOutcome> findByHearingId(Long hearingId);
}
