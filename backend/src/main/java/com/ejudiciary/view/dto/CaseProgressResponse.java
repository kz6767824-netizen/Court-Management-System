package com.ejudiciary.view.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.PartyRole;

/** GET /api/cases/{id} and /api/cases/{id}/progress: everything the case screen needs (UC-03, 05, 10). */
public record CaseProgressResponse(
        Long caseId,
        String caseNumber,
        String caseType,
        String title,
        String description,
        LocalDate filingDate,
        CaseStatus status,
        String judge,
        List<PartyView> parties,
        List<HearingView> hearings,
        List<HistoryView> history) {

    /** counsel = name of the party's current lawyer, or null. */
    public record PartyView(Long id, Long litigantId, String name, PartyRole partyRole, String counsel) {
    }

    public record OutcomeView(String outcomeType, String details, LocalDateTime recordedAt) {
    }

    public record HearingView(Long id, String hearingNumber, Long caseId, String caseNumber,
            LocalDateTime scheduledAt, String venue, HearingStatus status, OutcomeView outcome) {
    }

    public record HistoryView(Long id, LocalDateTime occurredAt, String eventType, String description,
            String resultingStatus) {
    }
}
