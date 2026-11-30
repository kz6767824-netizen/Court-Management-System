package com.ejudiciary.hearing;

import org.springframework.stereotype.Component;

import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.repository.HearingOutcomeRepository;
import com.ejudiciary.hearing.dto.HearingResponse;
import com.ejudiciary.hearing.dto.HearingResponse.OutcomeResponse;

/** Entity to DTO. Call it inside a transaction (lazy associations are read here). Also used by the cause list. */
@Component
public class HearingMapper {

    private final HearingOutcomeRepository outcomes;

    public HearingMapper(HearingOutcomeRepository outcomes) {
        this.outcomes = outcomes;
    }

    public HearingResponse toResponse(Hearing h) {
        OutcomeResponse outcome = outcomes.findByHearingId(h.getId())
                .map(o -> new OutcomeResponse(o.getOutcomeType(), o.getDetails(), o.getRecordedAt()))
                .orElse(null);
        return new HearingResponse(h.getId(), h.getHearingNumber(), h.getCourtCase().getId(),
                h.getCourtCase().getCaseNumber(), h.getCourtCase().getTitle(),
                h.getJudge().getId(), h.getJudge().getDisplayName(),
                h.getScheduledAt(), h.getVenue(), h.getStatus(), outcome);
    }
}
