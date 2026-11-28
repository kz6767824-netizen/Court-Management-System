package com.ejudiciary.cases;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.cases.CaseAccessService.Scope;
import com.ejudiciary.cases.dto.CaseSummaryResponse;
import com.ejudiciary.cases.dto.PartyInput;
import com.ejudiciary.cases.dto.RegisterCaseRequest;
import com.ejudiciary.cases.dto.StatusChangeRequest;
import com.ejudiciary.common.NumberGenerator;
import com.ejudiciary.common.exception.ConflictException;
import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.InvalidRequestException;
import com.ejudiciary.common.rules.CaseStatusRules;
import com.ejudiciary.domain.CaseParty;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.LegalRepresentation;
import com.ejudiciary.domain.PartyRole;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.LegalRepresentationRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.history.CaseHistoryService;
import com.ejudiciary.security.CurrentUser;

/**
 * UC-02 Register New Case, UC-03 Search / Retrieve Case, UC-05 Update Case Status.
 * Business rules live here; the controller only translates HTTP.
 */
@Service
@Transactional
public class CaseService {

    private final CourtCaseRepository cases;
    private final CasePartyRepository parties;
    private final LegalRepresentationRepository representations;
    private final UserAccountRepository users;
    private final HearingRepository hearings;
    private final CaseSearchRepository searchRepository;
    private final CaseAccessService access;
    private final CaseHistoryService history;
    private final NumberGenerator numbers;
    private final Clock clock;

    public CaseService(CourtCaseRepository cases, CasePartyRepository parties,
            LegalRepresentationRepository representations, UserAccountRepository users,
            HearingRepository hearings, CaseSearchRepository searchRepository, CaseAccessService access,
            CaseHistoryService history, NumberGenerator numbers, Clock clock) {
        this.cases = cases;
        this.parties = parties;
        this.representations = representations;
        this.users = users;
        this.hearings = hearings;
        this.searchRepository = searchRepository;
        this.access = access;
        this.history = history;
        this.numbers = numbers;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ UC-02

    /** UC-02: validate everything first, then create case, parties, optional counsel and the history entry. */
    public CaseSummaryResponse register(RegisterCaseRequest request, CurrentUser user) {
        requireRole(user, Role.CLERK);

        LocalDate today = LocalDate.now(clock);
        if (request.filingDate().isAfter(today)) {
            throw new InvalidRequestException("Filing date cannot be in the future");
        }
        validatePartyRoles(request.parties());

        // Resolve every litigant and lawyer before writing anything (UC-02 extension: invalid party data).
        List<UserAccount> litigants = new ArrayList<>();
        List<UserAccount> lawyers = new ArrayList<>();
        Set<Long> seenLitigants = new HashSet<>();
        for (PartyInput p : request.parties()) {
            if (!seenLitigants.add(p.litigantId())) {
                throw new InvalidRequestException("The same litigant cannot be added twice");
            }
            litigants.add(requireActive(p.litigantId(), Role.LITIGANT, "Litigant"));
            lawyers.add(p.lawyerId() == null ? null : requireActive(p.lawyerId(), Role.LAWYER, "Lawyer"));
        }

        CourtCase courtCase = new CourtCase();
        courtCase.setCaseNumber(numbers.next("CASE"));
        courtCase.setCaseType(request.caseType().trim().toUpperCase());
        courtCase.setTitle(request.title().trim());
        courtCase.setDescription(blankToNull(request.description()));
        courtCase.setFilingDate(request.filingDate());
        courtCase.setCurrentStatus(CaseStatusRules.INITIAL_STATUS);
        courtCase.setRegisteredBy(users.getReferenceById(user.userId()));
        courtCase = cases.save(courtCase);

        for (int i = 0; i < request.parties().size(); i++) {
            PartyInput input = request.parties().get(i);
            CaseParty party = new CaseParty();
            party.setCourtCase(courtCase);
            party.setLitigant(litigants.get(i));
            party.setPartyRole(input.partyRole());
            party.setJoinedOn(today);
            party = parties.save(party);

            UserAccount lawyer = lawyers.get(i);
            if (lawyer != null) {
                LegalRepresentation representation = new LegalRepresentation();
                representation.setCaseParty(party);
                representation.setLawyer(lawyer);
                representation.setStartsOn(today);
                representations.save(representation);
            }
        }

        history.record(courtCase.getId(), HistoryEventType.REGISTRATION,
                "Case registered with " + request.parties().size() + " parties",
                courtCase.getCurrentStatus(), user.userId());
        return toSummary(courtCase);
    }

    // ------------------------------------------------------------------ UC-03

    /** UC-03: results are limited to the cases the caller may see (section 6). */
    @Transactional(readOnly = true)
    public List<CaseSummaryResponse> search(CaseSearchCriteria criteria, CurrentUser user) {
        Scope scope = access.scopeOf(user);
        if (!scope.all() && scope.caseIds().isEmpty()) {
            return List.of();
        }
        var spec = CaseSpecifications.matching(criteria, scope.all() ? null : scope.caseIds());
        return searchRepository.findAll(spec, Sort.by(Sort.Direction.DESC, "id")).stream()
                .map(this::toSummary)
                .toList();
    }

    // ------------------------------------------------------------------ UC-05

    /** UC-05 step "show allowed statuses". */
    @Transactional(readOnly = true)
    public List<CaseStatus> allowedTransitions(Long caseId, CurrentUser user) {
        requireRole(user, Role.CLERK, Role.JUDGE);
        CourtCase courtCase = access.requireAccess(caseId, user);
        return List.copyOf(CaseStatusRules.allowedFrom(courtCase.getCurrentStatus()));
    }

    /** UC-05: change status if the transition is legal; the change and its history entry commit together. */
    public CaseSummaryResponse changeStatus(Long caseId, StatusChangeRequest request, CurrentUser user) {
        requireRole(user, Role.CLERK, Role.JUDGE);
        CourtCase courtCase = access.requireAccess(caseId, user);

        CaseStatus from = courtCase.getCurrentStatus();
        CaseStatus to = request.newStatus();
        if (!CaseStatusRules.canTransition(from, to)) {
            throw new ConflictException("A case cannot move from " + from + " to " + to);
        }
        courtCase.setCurrentStatus(to);
        cases.save(courtCase);

        history.record(caseId, HistoryEventType.STATUS_UPDATE,
                "Status changed from " + from + " to " + to + ". Reason: " + request.reason().trim(),
                to, user.userId());
        return toSummary(courtCase);
    }

    // ---------------------------------------------------------------- helpers

    private CaseSummaryResponse toSummary(CourtCase c) {
        List<String> names = parties.findByCourtCaseId(c.getId()).stream()
                .map(p -> p.getLitigant().getDisplayName())
                .toList();
        return new CaseSummaryResponse(c.getId(), c.getCaseNumber(), c.getCaseType(), c.getTitle(),
                c.getCurrentStatus(), names, nextHearing(c.getId()));
    }

    /** The earliest SCHEDULED hearing that has not happened yet, or null. */
    private LocalDateTime nextHearing(Long caseId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return hearings.findByCourtCaseIdOrderByScheduledAtAscIdAsc(caseId).stream()
                .filter(h -> h.getStatus() == HearingStatus.SCHEDULED)
                .map(Hearing::getScheduledAt)
                .filter(t -> t != null && !t.isBefore(now))
                .min(LocalDateTime::compareTo)
                .orElse(null);
    }

    private static void validatePartyRoles(List<PartyInput> inputs) {
        boolean plaintiff = inputs.stream().anyMatch(p -> p.partyRole() == PartyRole.PLAINTIFF);
        boolean defendant = inputs.stream().anyMatch(p -> p.partyRole() == PartyRole.DEFENDANT);
        if (!plaintiff || !defendant) {
            throw new InvalidRequestException("A case needs at least one plaintiff and one defendant");
        }
    }

    private UserAccount requireActive(Long userId, Role expectedRole, String label) {
        return users.findById(userId)
                .filter(u -> u.getRole() == expectedRole && u.isActive())
                .orElseThrow(() -> new InvalidRequestException(
                        label + " " + userId + " does not exist or is not an active " + label.toLowerCase()));
    }

    private static void requireRole(CurrentUser user, Role... allowed) {
        for (Role r : allowed) {
            if (user.role() == r) {
                return;
            }
        }
        throw new ForbiddenException("Your role is not allowed to perform this action");
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.trim();
    }
}
