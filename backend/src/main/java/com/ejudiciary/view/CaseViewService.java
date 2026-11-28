package com.ejudiciary.view;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.cases.CaseAccessService;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.LegalRepresentation;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.repository.CaseHistoryEntryRepository;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.HearingOutcomeRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.LegalRepresentationRepository;
import com.ejudiciary.security.CurrentUser;
import com.ejudiciary.view.dto.CaseProgressResponse;
import com.ejudiciary.view.dto.CaseProgressResponse.HearingView;
import com.ejudiciary.view.dto.CaseProgressResponse.HistoryView;
import com.ejudiciary.view.dto.CaseProgressResponse.OutcomeView;
import com.ejudiciary.view.dto.CaseProgressResponse.PartyView;

/** UC-10 View Case Progress and History (read-only). Access is checked with the section 6 rules. */
@Service
@Transactional(readOnly = true)
public class CaseViewService {

    private final CaseAccessService access;
    private final CasePartyRepository parties;
    private final LegalRepresentationRepository representations;
    private final JudgeAssignmentRepository judgeAssignments;
    private final HearingRepository hearings;
    private final HearingOutcomeRepository outcomes;
    private final CaseHistoryEntryRepository historyEntries;

    public CaseViewService(CaseAccessService access, CasePartyRepository parties,
            LegalRepresentationRepository representations, JudgeAssignmentRepository judgeAssignments,
            HearingRepository hearings, HearingOutcomeRepository outcomes,
            CaseHistoryEntryRepository historyEntries) {
        this.access = access;
        this.parties = parties;
        this.representations = representations;
        this.judgeAssignments = judgeAssignments;
        this.hearings = hearings;
        this.outcomes = outcomes;
        this.historyEntries = historyEntries;
    }

    public CaseProgressResponse progress(Long caseId, CurrentUser user) {
        CourtCase c = access.requireAccess(caseId, user);

        Map<Long, String> counselByParty = representations.findCurrentByCaseId(caseId).stream()
                .collect(Collectors.toMap(
                        (LegalRepresentation lr) -> lr.getCaseParty().getId(),
                        lr -> lr.getLawyer().getDisplayName(),
                        (first, second) -> first));

        List<PartyView> partyViews = parties.findByCourtCaseId(caseId).stream()
                .map(p -> new PartyView(p.getId(), p.getLitigant().getId(), p.getLitigant().getDisplayName(),
                        p.getPartyRole(), counselByParty.get(p.getId())))
                .toList();

        String judge = judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(caseId)
                .map(ja -> ja.getJudge().getDisplayName())
                .orElse(null);

        // Lawyers and litigants only see hearings the judge has approved; PENDING ones are internal.
        boolean hidePending = user.role() == Role.LAWYER || user.role() == Role.LITIGANT;
        List<HearingView> hearingViews = hearings.findByCourtCaseIdOrderByScheduledAtAscIdAsc(caseId).stream()
                .filter(h -> !(hidePending && h.getStatus() == HearingStatus.PENDING))
                .map(h -> toHearingView(h, c))
                .toList();

        List<HistoryView> historyViews = historyEntries.findByCourtCaseIdOrderByOccurredAtAscIdAsc(caseId).stream()
                .map(e -> new HistoryView(e.getId(), e.getOccurredAt(), e.getEventType().name(),
                        e.getDescription(), e.getResultingStatus()))
                .toList();

        return new CaseProgressResponse(c.getId(), c.getCaseNumber(), c.getCaseType(), c.getTitle(),
                c.getDescription(), c.getFilingDate(), c.getCurrentStatus(), judge,
                partyViews, hearingViews, historyViews);
    }

    /** GET /api/cases/{id}/history */
    public List<HistoryView> history(Long caseId, CurrentUser user) {
        return progress(caseId, user).history();
    }

    private HearingView toHearingView(Hearing h, CourtCase c) {
        OutcomeView outcome = outcomes.findByHearingId(h.getId())
                .map(o -> new OutcomeView(o.getOutcomeType(), o.getDetails(), o.getRecordedAt()))
                .orElse(null);
        return new HearingView(h.getId(), h.getHearingNumber(), c.getId(), c.getCaseNumber(),
                h.getScheduledAt(), h.getVenue(), h.getStatus(), outcome);
    }
}
