package com.ejudiciary.hearing.dto;

import java.time.LocalDateTime;

import com.ejudiciary.domain.HearingStatus;

/** One hearing as the screens show it (UC-06, 07, 08, 09). scheduledAt is null while a hearing is ADJOURNED. */
public record HearingResponse(
        Long id,
        String hearingNumber,
        Long caseId,
        String caseNumber,
        String caseTitle,
        Long judgeId,
        String judge,
        LocalDateTime scheduledAt,
        String venue,
        HearingStatus status,
        OutcomeResponse outcome) {

    public record OutcomeResponse(String outcomeType, String details, LocalDateTime recordedAt) {
    }
}
