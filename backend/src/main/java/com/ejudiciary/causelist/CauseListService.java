package com.ejudiciary.causelist;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.causelist.dto.CauseListResponse;
import com.ejudiciary.common.NumberGenerator;
import com.ejudiciary.common.exception.ConflictException;
import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.domain.CauseList;
import com.ejudiciary.domain.CauseListEntry;
import com.ejudiciary.domain.Hearing;
import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.domain.Role;
import com.ejudiciary.domain.repository.CauseListEntryRepository;
import com.ejudiciary.domain.repository.CauseListRepository;
import com.ejudiciary.domain.repository.HearingRepository;
import com.ejudiciary.hearing.HearingMapper;
import com.ejudiciary.security.CurrentUser;

/**
 * UC-08 Generate and Publish Cause List (decision D3: one list per date).
 * The entries are the SCHEDULED hearings of that date in time order. An unpublished list is rebuilt in place (same
 * list number); a published list is final (409).
 */
@Service
@Transactional
public class CauseListService {

    private final CauseListRepository lists;
    private final CauseListEntryRepository entries;
    private final HearingRepository hearings;
    private final HearingMapper hearingMapper;
    private final NumberGenerator numbers;
    private final Clock clock;

    public CauseListService(CauseListRepository lists, CauseListEntryRepository entries, HearingRepository hearings,
            HearingMapper hearingMapper, NumberGenerator numbers, Clock clock) {
        this.lists = lists;
        this.entries = entries;
        this.hearings = hearings;
        this.hearingMapper = hearingMapper;
        this.numbers = numbers;
        this.clock = clock;
    }

    public CauseListResponse generate(LocalDate date, CurrentUser user) {
        requireClerk(user);
        Optional<CauseList> existing = lists.findByHearingDateOrderByGeneratedAtDescIdDesc(date).stream().findFirst();
        CauseList list;
        if (existing.isPresent()) {
            list = existing.get();
            if (list.isPublished()) {
                throw new ConflictException("The cause list for " + date + " (" + list.getListNumber()
                        + ") is already published and cannot be changed");
            }
        } else {
            list = new CauseList();
            list.setListNumber(numbers.next("CL"));
            list.setHearingDate(date);
            list.setPublished(false);
        }
        list.setGeneratedAt(LocalDateTime.now(clock));
        try {
            list = lists.saveAndFlush(list);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("A cause list for " + date + " was just created by someone else: open it instead");
        }
        fillEntries(list);
        return toResponse(list);
    }

    public CauseListResponse publish(Long id, CurrentUser user) {
        requireClerk(user);
        CauseList list = lists.findById(id).orElseThrow(() -> new NotFoundException("Cause list not found"));
        if (list.isPublished()) {
            throw new ConflictException("Cause list " + list.getListNumber() + " is already published");
        }
        // Hearings may have changed since the preview: rebuild the entries so the published list is current.
        list.setGeneratedAt(LocalDateTime.now(clock));
        fillEntries(list);
        list.setPublished(true);
        lists.saveAndFlush(list);
        return toResponse(list);
    }

    @Transactional(readOnly = true)
    public List<CauseListResponse> byDate(LocalDate date, CurrentUser user) {
        if (user.role() == Role.CLERK) {
            return lists.findByHearingDateOrderByGeneratedAtDescIdDesc(date).stream().map(this::toResponse).toList();
        }
        Optional<CauseList> published = lists.findFirstByHearingDateAndPublishedTrueOrderByGeneratedAtDescIdDesc(date);
        return published.map(this::toResponse).stream().toList();
    }

    // ---------------------------------------------------------------- helpers

    private void fillEntries(CauseList list) {
        entries.deleteByCauseListId(list.getId());
        entries.flush();
        LocalDate date = list.getHearingDate();
        List<Hearing> scheduled = hearings.findByScheduledAtBetweenAndStatusOrderByScheduledAtAsc(
                date.atStartOfDay(), date.atTime(LocalTime.MAX), HearingStatus.SCHEDULED);
        int sequence = 1;
        for (Hearing hearing : scheduled) {
            CauseListEntry entry = new CauseListEntry();
            entry.setCauseList(list);
            entry.setHearing(hearing);
            entry.setSequenceNumber(sequence++);
            entries.save(entry);
        }
        entries.flush();
    }

    private CauseListResponse toResponse(CauseList list) {
        List<CauseListResponse.Entry> rows = entries.findByCauseListIdOrderBySequenceNumberAsc(list.getId()).stream()
                .map(e -> new CauseListResponse.Entry(e.getSequenceNumber(), hearingMapper.toResponse(e.getHearing())))
                .toList();
        return new CauseListResponse(list.getId(), list.getListNumber(), list.getHearingDate(),
                list.getGeneratedAt(), list.isPublished(), rows);
    }

    private static void requireClerk(CurrentUser user) {
        if (user.role() != Role.CLERK) {
            throw new ForbiddenException("Only a clerk can generate or publish cause lists");
        }
    }
}
