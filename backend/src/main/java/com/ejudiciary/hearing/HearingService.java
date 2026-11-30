package com.ejudiciary.hearing;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.cases.CaseAccessService;
import com.ejudiciary.common.NumberGenerator;
import com.ejudiciary.common.exception.ConflictException;
import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.InvalidRequestException;
import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.common.rules.HearingStatusRules;
import com.ejudiciary.common.rules.SlotRules;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingOutcome;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.HistoryEventType;
import com.ejudiciary.domain.JudgeAssignment;
import com.ejudiciary.domain.JudgeProfile;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.UserAccount;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.domain.repository.HearingOutcomeRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.domain.repository.JudgeAssignmentRepository;
import com.ejudiciary.domain.repository.JudgeProfileRepository;
import com.ejudiciary.hearing.dto.AdjournRequest;
import com.ejudiciary.hearing.dto.HearingResponse;
import com.ejudiciary.hearing.dto.ProposeHearingRequest;
import com.ejudiciary.hearing.dto.RecordOutcomeRequest;
import com.ejudiciary.hearing.dto.RescheduleRequest;
import com.ejudiciary.history.CaseHistoryService;
import com.ejudiciary.security.CurrentUser;

import jakarta.persistence.criteria.Predicate;

/**
 * UC-06 Schedule Hearing, UC-07 Reschedule/Adjourn Hearing, UC-09 Record Hearing Outcome.
 * Rules: ARCHITECTURE.md section 5 and docs/decisions.md (D1, D2, D4, D7, D8).
 * Every change writes its case history entry in the same transaction.
 */
@Service
@Transactional
public class HearingService {

    /**
     * Statuses that hold a judge's slot. Every hearing that still has a date holds it: the DB constraint
     * UNIQUE (judge_id, scheduled_at) covers all statuses, so a COMPLETED hearing keeps its slot too (an ADJOURNED
     * one has no date). Checking only PENDING and SCHEDULED offered such a slot as free and then failed at the
     * constraint. See decision D10.
     */
    private static final Set<HearingStatus> OCCUPYING = EnumSet.allOf(HearingStatus.class);
    private static final DateTimeFormatter FORMAT = DateTimeFormatter.ofPattern("d MMM yyyy HH:mm", Locale.ENGLISH);
    private static final long MAX_SLOT_RANGE_DAYS = 62;

    private final HearingRepository hearings;
    private final HearingSearchRepository search;
    private final CourtCaseRepository cases;
    private final CaseAccessService access;
    private final JudgeAssignmentRepository judgeAssignments;
    private final JudgeProfileRepository judgeProfiles;
    private final HearingOutcomeRepository outcomes;
    private final CaseHistoryService history;
    private final NumberGenerator numbers;
    private final SlotRules slotRules;
    private final Clock clock;
    private final HearingMapper mapper;

    public HearingService(HearingRepository hearings, HearingSearchRepository search, CourtCaseRepository cases,
            CaseAccessService access, JudgeAssignmentRepository judgeAssignments,
            JudgeProfileRepository judgeProfiles, HearingOutcomeRepository outcomes, CaseHistoryService history,
            NumberGenerator numbers, SlotRules slotRules, Clock clock, HearingMapper mapper) {
        this.hearings = hearings;
        this.search = search;
        this.cases = cases;
        this.access = access;
        this.judgeAssignments = judgeAssignments;
        this.judgeProfiles = judgeProfiles;
        this.outcomes = outcomes;
        this.history = history;
        this.numbers = numbers;
        this.slotRules = slotRules;
        this.clock = clock;
        this.mapper = mapper;
    }

    // ------------------------------------------------------------------ UC-06

    @Transactional(readOnly = true)
    public List<LocalDateTime> availableSlots(Long caseId, LocalDate from, LocalDate to, CurrentUser user) {
        requireRole(user, Role.CLERK);
        CourtCase courtCase = findCase(caseId);
        requireOpenCase(courtCase);
        UserAccount judge = currentJudge(caseId);
        if (from.isAfter(to)) {
            throw new InvalidRequestException("'from' must not be after 'to'");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_SLOT_RANGE_DAYS) {
            throw new InvalidRequestException("Ask for at most " + MAX_SLOT_RANGE_DAYS + " days at a time");
        }
        Set<LocalDateTime> taken = hearings.findByJudgeIdAndScheduledAtBetweenAndStatusIn(
                judge.getId(), from.atStartOfDay(), to.atTime(LocalTime.MAX), OCCUPYING)
                .stream().map(Hearing::getScheduledAt).collect(java.util.stream.Collectors.toSet());
        return slotRules.slotsBetween(from, to).stream().filter(s -> !taken.contains(s)).toList();
    }

    public HearingResponse propose(ProposeHearingRequest request, CurrentUser user) {
        requireRole(user, Role.CLERK);
        CourtCase courtCase = findCase(request.caseId());
        requireOpenCase(courtCase);
        UserAccount judge = currentJudge(courtCase.getId());
        LocalDateTime at = request.scheduledAt();
        validateSlot(at);
        requireFree(judge.getId(), at);

        Hearing hearing = new Hearing();
        hearing.setHearingNumber(numbers.next("HRG"));
        hearing.setCourtCase(courtCase);
        hearing.setJudge(judge);
        hearing.setScheduledAt(at);
        hearing.setVenue(venueOrDefault(request.venue(), judge));
        hearing.setStatus(HearingStatusRules.INITIAL_STATUS);
        hearing = saveChecked(hearing);

        history.record(courtCase.getId(), HistoryEventType.HEARING_PROPOSED,
                "Hearing " + hearing.getHearingNumber() + " proposed for " + FORMAT.format(at)
                        + " before " + judge.getDisplayName() + ", waiting for the judge's approval",
                courtCase.getCurrentStatus(), user.userId());
        return mapper.toResponse(hearing);
    }

    @Transactional(readOnly = true)
    public List<HearingResponse> pending(CurrentUser user) {
        return list(null, HearingStatus.PENDING, null, user);
    }

    public HearingResponse approve(Long hearingId, CurrentUser user) {
        requireRole(user, Role.JUDGE);
        Hearing hearing = findHearing(hearingId);
        CourtCase courtCase = access.requireAccess(hearing.getCourtCase().getId(), user);
        if (!HearingStatusRules.canApprove(hearing.getStatus())) {
            throw new ConflictException("Only a PENDING hearing can be approved; this one is "
                    + hearing.getStatus());
        }
        requireOpenCase(courtCase);
        if (hearing.getScheduledAt().isBefore(LocalDateTime.now(clock))) {
            throw new ConflictException("The proposed slot is in the past: ask the clerk to reschedule it first");
        }
        hearing.setStatus(HearingStatus.SCHEDULED);
        hearings.saveAndFlush(hearing);
        history.record(courtCase.getId(), HistoryEventType.HEARING_SCHEDULED,
                "Hearing " + hearing.getHearingNumber() + " approved by " + user.displayName()
                        + " and scheduled for " + FORMAT.format(hearing.getScheduledAt()),
                courtCase.getCurrentStatus(), user.userId());
        return mapper.toResponse(hearing);
    }

    // ------------------------------------------------------- D7 read endpoints

    @Transactional(readOnly = true)
    public List<HearingResponse> list(Long caseId, HearingStatus status, LocalDate date, CurrentUser user) {
        requireRole(user, Role.CLERK, Role.JUDGE);
        if (caseId != null) {
            access.requireAccess(caseId, user);
        }
        CaseAccessService.Scope scope = access.scopeOf(user);
        if (!scope.all() && scope.caseIds().isEmpty()) {
            return List.of();
        }
        Specification<Hearing> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (!scope.all()) {
                predicates.add(root.get("courtCase").<Long>get("id").in(scope.caseIds()));
            }
            if (caseId != null) {
                predicates.add(cb.equal(root.get("courtCase").<Long>get("id"), caseId));
            }
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (date != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDateTime>get("scheduledAt"), date.atStartOfDay()));
                predicates.add(cb.lessThan(root.<LocalDateTime>get("scheduledAt"), date.plusDays(1).atStartOfDay()));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        return search.findAll(spec, Sort.by("scheduledAt").ascending().and(Sort.by("id").ascending()))
                .stream().map(mapper::toResponse).toList();
    }

    @Transactional(readOnly = true)
    public HearingResponse get(Long hearingId, CurrentUser user) {
        requireRole(user, Role.CLERK, Role.JUDGE);
        Hearing hearing = findHearing(hearingId);
        access.requireAccess(hearing.getCourtCase().getId(), user);
        return mapper.toResponse(hearing);
    }

    // ------------------------------------------------------------------ UC-07

    public HearingResponse reschedule(Long hearingId, RescheduleRequest request, CurrentUser user) {
        requireRole(user, Role.CLERK);
        Hearing hearing = findHearing(hearingId);
        CourtCase courtCase = hearing.getCourtCase();
        HearingStatus before = hearing.getStatus();
        // D1: a PENDING hearing can also be rescheduled (stays PENDING until the judge approves it).
        if (!(HearingStatusRules.canReschedule(before) || before == HearingStatus.PENDING)) {
            throw new ConflictException("A " + before + " hearing cannot be rescheduled");
        }
        requireOpenCase(courtCase);
        LocalDateTime newAt = request.newDateTime();
        validateSlot(newAt);
        if (newAt.equals(hearing.getScheduledAt())) {
            throw new InvalidRequestException("The new date and time is the same as the current one");
        }
        UserAccount judge = currentJudge(courtCase.getId());
        requireFree(judge.getId(), newAt);

        LocalDateTime oldAt = hearing.getScheduledAt();
        hearing.setJudge(judge);
        hearing.setScheduledAt(newAt);
        if (before == HearingStatus.ADJOURNED) {
            hearing.setStatus(HearingStatus.SCHEDULED);
        }
        hearing = saveChecked(hearing);

        history.record(courtCase.getId(), HistoryEventType.HEARING_RESCHEDULED,
                "Hearing " + hearing.getHearingNumber() + (before == HearingStatus.PENDING ? " proposed date changed" : " rescheduled")
                        + " from " + (oldAt == null ? "no date" : FORMAT.format(oldAt)) + " to " + FORMAT.format(newAt)
                        + ". Reason: " + request.reason().trim(),
                courtCase.getCurrentStatus(), user.userId());
        return mapper.toResponse(hearing);
    }

    public HearingResponse adjourn(Long hearingId, AdjournRequest request, CurrentUser user) {
        requireRole(user, Role.CLERK);
        Hearing hearing = findHearing(hearingId);
        CourtCase courtCase = hearing.getCourtCase();
        if (!HearingStatusRules.canAdjourn(hearing.getStatus())) {
            throw new ConflictException("Only a SCHEDULED hearing can be adjourned; this one is "
                    + hearing.getStatus());
        }
        // D8: adjourning stays allowed on a DISPOSED or CLOSED case (it cancels a date).
        LocalDateTime oldAt = hearing.getScheduledAt();
        hearing.setStatus(HearingStatus.ADJOURNED);
        hearing.setScheduledAt(null);
        hearings.saveAndFlush(hearing);

        history.record(courtCase.getId(), HistoryEventType.HEARING_ADJOURNED,
                "Hearing " + hearing.getHearingNumber() + " adjourned without a new date (was "
                        + FORMAT.format(oldAt) + "). Reason: " + request.reason().trim(),
                courtCase.getCurrentStatus(), user.userId());
        return mapper.toResponse(hearing);
    }

    // ------------------------------------------------------------------ UC-09

    public HearingResponse recordOutcome(Long hearingId, RecordOutcomeRequest request, CurrentUser user) {
        requireRole(user, Role.JUDGE, Role.CLERK); // D2
        Hearing hearing = findHearing(hearingId);
        CourtCase courtCase = access.requireAccess(hearing.getCourtCase().getId(), user);
        if (!HearingStatusRules.canRecordOutcome(hearing.getStatus())) {
            throw new ConflictException("An outcome can be recorded only for a SCHEDULED hearing; this one is "
                    + hearing.getStatus());
        }
        if (outcomes.findByHearingId(hearingId).isPresent()) {
            throw new ConflictException("An outcome is already recorded for this hearing");
        }
        // D4: allowed even if the case has meanwhile become DISPOSED or CLOSED. OQ-4: the case status is not changed.
        HearingOutcome outcome = new HearingOutcome();
        outcome.setHearing(hearing);
        outcome.setRecordedAt(LocalDateTime.now(clock));
        outcome.setOutcomeType(request.outcomeType().trim());
        outcome.setDetails(blankToNull(request.details()));
        outcomes.save(outcome);
        hearing.setStatus(HearingStatus.COMPLETED);
        hearings.saveAndFlush(hearing);

        String details = blankToNull(request.details());
        history.record(courtCase.getId(), HistoryEventType.OUTCOME_RECORDED,
                "Outcome recorded for hearing " + hearing.getHearingNumber() + ": " + outcome.getOutcomeType()
                        + (details == null ? "" : " - " + details),
                courtCase.getCurrentStatus(), user.userId());
        return mapper.toResponse(hearing);
    }

    // ---------------------------------------------------------------- helpers

    private CourtCase findCase(Long caseId) {
        return cases.findById(caseId).orElseThrow(() -> new NotFoundException("Case not found"));
    }

    private Hearing findHearing(Long hearingId) {
        return hearings.findById(hearingId).orElseThrow(() -> new NotFoundException("Hearing not found"));
    }

    /** D4: no new, approved or rescheduled hearings once the case is disposed or closed. */
    private static void requireOpenCase(CourtCase courtCase) {
        CaseStatus status = courtCase.getCurrentStatus();
        if (status == CaseStatus.DISPOSED || status == CaseStatus.CLOSED) {
            throw new ConflictException("Case " + courtCase.getCaseNumber() + " is " + status
                    + ": hearings can no longer be added or moved");
        }
    }

    private UserAccount currentJudge(Long caseId) {
        return judgeAssignments.findByCourtCaseIdAndEndedOnIsNull(caseId)
                .map(JudgeAssignment::getJudge)
                .orElseThrow(() -> new ConflictException(
                        "This case has no judge yet: an administrator must assign one first"));
    }

    private void validateSlot(LocalDateTime slot) {
        slotRules.violation(slot).ifPresent(v -> {
            throw new InvalidRequestException(switch (v) {
                case NOT_WORKING_DAY -> "Hearings are held Monday to Friday only";
                case OUTSIDE_HOURS -> "Hearings are held between 09:00 and 16:00 (the last slot starts at 15:30)";
                case NOT_ALIGNED -> "A hearing must start on a 30-minute slot (for example 10:00 or 10:30)";
                case IN_PAST -> "The date and time are in the past";
            });
        });
    }

    private void requireFree(Long judgeId, LocalDateTime at) {
        if (hearings.existsByJudgeIdAndScheduledAtAndStatusIn(judgeId, at, OCCUPYING)) {
            throw new ConflictException("The judge already has a hearing at " + FORMAT.format(at));
        }
    }

    /** The DB unique constraint (judge_id, scheduled_at) is the last line of defence against a race. */
    private Hearing saveChecked(Hearing hearing) {
        try {
            return hearings.saveAndFlush(hearing);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("That slot has just been taken by another hearing: pick another time");
        }
    }

    private String venueOrDefault(String venue, UserAccount judge) {
        String given = blankToNull(venue);
        if (given != null) {
            return given;
        }
        return judgeProfiles.findById(judge.getId())
                .map(JudgeProfile::getCourtroomNo)
                .map(HearingService::blankToNull)
                .map(n -> n.matches("\\d+") ? "Courtroom " + n : n)
                .orElse(null);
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
