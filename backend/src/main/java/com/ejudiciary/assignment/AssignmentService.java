package com.ejudiciary.assignment;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.assignment.dto.AssignCounselRequest;
import com.ejudiciary.assignment.dto.AssignJudgeRequest;
import com.ejudiciary.common.exception.ConflictException;
import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.InvalidRequestException;
import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.domain.CaseParty;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.LegalRepresentation;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CasePartyRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.LegalRepresentationRepository;
import com.ejudiciary.domain.repository.UserAccountRepository;
import com.ejudiciary.history.CaseHistoryService;
import com.ejudiciary.security.CurrentUser;

import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;

/**
 * UC-04 Assign Judge and Lawyer (ADMIN only).
 *
 * Judge reassignment is all-or-nothing in one transaction: end the old assignment, create the new one, move
 * the case's open future hearings to the new judge, write JUDGE_ASSIGNED. If the new judge is already booked
 * at any of the moved times the whole request fails with 409 and nothing is changed.
 */
@Service
@Transactional
public class AssignmentService {

    private static final EnumSet<HearingStatus> ALL_STATUSES = EnumSet.allOf(HearingStatus.class);

    private final EntityManager em;
    private final UserAccountRepository users;
    private final JudgeAssignmentRepository judgeAssignments;
    private final CasePartyRepository parties;
    private final LegalRepresentationRepository representations;
    private final HearingRepository hearings;
    private final CaseHistoryService history;
    private final Clock clock;

    public AssignmentService(EntityManager em, UserAccountRepository users,
            JudgeAssignmentRepository judgeAssignments, CasePartyRepository parties,
            LegalRepresentationRepository representations, HearingRepository hearings,
            CaseHistoryService history, Clock clock) {
        this.em = em;
        this.users = users;
        this.judgeAssignments = judgeAssignments;
        this.parties = parties;
        this.representations = representations;
        this.hearings = hearings;
        this.history = history;
        this.clock = clock;
    }

    // ------------------------------------------------------------------ UC-04 judge

    public void assignJudge(Long caseId, AssignJudgeRequest request, CurrentUser user) {
        requireAdmin(user);
        CourtCase courtCase = lockCase(caseId);
        UserAccount newJudge = requireActive(request.judgeId(), Role.JUDGE, "Judge");

        LocalDate today = LocalDate.now(clock);
        LocalDateTime now = LocalDateTime.now(clock);

        Optional<JudgeAssignment> current = judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(caseId);
        if (current.isPresent() && current.get().getJudge().getId().equals(newJudge.getId())) {
            throw new ConflictException(newJudge.getDisplayName() + " is already the judge of this case");
        }

        // Open future hearings: not COMPLETED, and no date yet or a date still ahead. Everything else keeps its judge.
        List<Hearing> toMove = hearings.findByCourtCaseIdOrderByScheduledAtAscIdAsc(caseId).stream()
                .filter(h -> h.getStatus() != HearingStatus.COMPLETED)
                .filter(h -> h.getScheduledAt() == null || h.getScheduledAt().isAfter(now))
                .toList();

        // Check every moved time BEFORE changing anything (the DB unique constraint covers all statuses).
        List<String> clashes = toMove.stream()
                .filter(h -> h.getScheduledAt() != null)
                .filter(h -> hearings.existsByJudgeIdAndScheduledAtAndStatusIn(
                        newJudge.getId(), h.getScheduledAt(), ALL_STATUSES))
                .map(h -> h.getHearingNumber() + " at " + h.getScheduledAt())
                .toList();
        if (!clashes.isEmpty()) {
            throw new ConflictException(newJudge.getDisplayName()
                    + " already has a hearing at the same time as one of this case's hearings. Nothing was changed.",
                    clashes);
        }

        current.ifPresent(a -> {
            a.setEndedOn(today);
            judgeAssignments.save(a);
        });
        JudgeAssignment assignment = new JudgeAssignment();
        assignment.setCourtCase(courtCase);
        assignment.setJudge(newJudge);
        assignment.setAssignedOn(today);
        judgeAssignments.save(assignment);

        toMove.forEach(h -> h.setJudge(newJudge));
        hearings.saveAllAndFlush(toMove);

        String previous = current.map(a -> a.getJudge().getDisplayName()).orElse(null);
        String description = previous == null
                ? "Judge " + newJudge.getDisplayName() + " assigned"
                : "Judge changed from " + previous + " to " + newJudge.getDisplayName();
        if (!toMove.isEmpty()) {
            description += ". " + toMove.size() + " open hearing(s) moved to the new judge";
        }
        history.record(caseId, HistoryEventType.JUDGE_ASSIGNED, description,
                courtCase.getCurrentStatus(), user.userId());
    }

    // ---------------------------------------------------------------- UC-04 counsel

    public void assignCounsel(Long caseId, AssignCounselRequest request, CurrentUser user) {
        requireAdmin(user);
        CourtCase courtCase = lockCase(caseId);

        CaseParty party = parties.findById(request.casePartyId())
                .filter(p -> p.getCourtCase().getId().equals(caseId))
                .orElseThrow(() -> new InvalidRequestException(
                        "Party " + request.casePartyId() + " does not belong to this case"));
        UserAccount lawyer = requireActive(request.lawyerId(), Role.LAWYER, "Lawyer");

        LocalDate today = LocalDate.now(clock);
        Optional<LegalRepresentation> current = representations.findByCasePartyIdAndEndsOnIsNull(party.getId());
        if (current.isPresent() && current.get().getLawyer().getId().equals(lawyer.getId())) {
            throw new ConflictException(lawyer.getDisplayName() + " already represents this party");
        }
        current.ifPresent(r -> {
            r.setEndsOn(today);
            representations.save(r);
        });
        LegalRepresentation representation = new LegalRepresentation();
        representation.setCaseParty(party);
        representation.setLawyer(lawyer);
        representation.setStartsOn(today);
        representations.save(representation);

        String partyName = party.getLitigant().getDisplayName() + " (" + party.getPartyRole() + ")";
        String description = current.isPresent()
                ? "Counsel for " + partyName + " changed from " + current.get().getLawyer().getDisplayName()
                        + " to " + lawyer.getDisplayName()
                : "Counsel " + lawyer.getDisplayName() + " assigned to " + partyName;
        history.record(caseId, HistoryEventType.COUNSEL_ASSIGNED, description,
                courtCase.getCurrentStatus(), user.userId());
    }

    // ---------------------------------------------------------------- helpers

    /** Serialises concurrent assignments on the same case (row lock held until commit). */
    private CourtCase lockCase(Long caseId) {
        CourtCase found = em.find(CourtCase.class, caseId, LockModeType.PESSIMISTIC_WRITE);
        if (found == null) {
            throw new NotFoundException("Case not found");
        }
        return found;
    }

    private UserAccount requireActive(Long userId, Role expectedRole, String label) {
        return users.findById(userId)
                .filter(u -> u.getRole() == expectedRole && u.isActive())
                .orElseThrow(() -> new InvalidRequestException(
                        label + " " + userId + " does not exist or is not an active " + label.toLowerCase()));
    }

    private static void requireAdmin(CurrentUser user) {
        if (user.role() != Role.ADMIN) {
            throw new ForbiddenException("Only an administrator can assign judges and lawyers");
        }
    }
}
