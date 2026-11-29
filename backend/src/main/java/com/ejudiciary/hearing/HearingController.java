package com.ejudiciary.hearing;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ejudiciary.domain.HearingStatus;
import com.ejudiciary.hearing.dto.AdjournRequest;
import com.ejudiciary.hearing.dto.HearingResponse;
import com.ejudiciary.hearing.dto.ProposeHearingRequest;
import com.ejudiciary.hearing.dto.RecordOutcomeRequest;
import com.ejudiciary.hearing.dto.RescheduleRequest;
import com.ejudiciary.security.CurrentUserProvider;

import jakarta.validation.Valid;

/** UC-06, UC-07, UC-09. HTTP only: every rule is in HearingService. */
@RestController
@RequestMapping("/api/hearings")
public class HearingController {

    private final HearingService service;
    private final CurrentUserProvider currentUser;

    public HearingController(HearingService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** UC-06 */
    @GetMapping("/available-slots")
    public List<LocalDateTime> availableSlots(
            @RequestParam("caseId") Long caseId,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.availableSlots(caseId, from, to, currentUser.get());
    }

    /** UC-06 */
    @PostMapping
    public ResponseEntity<HearingResponse> propose(@Valid @RequestBody ProposeHearingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.propose(request, currentUser.get()));
    }

    /** UC-06: hearings waiting for approval (a judge sees own cases, a clerk sees all). */
    @GetMapping("/pending")
    public List<HearingResponse> pending() {
        return service.pending(currentUser.get());
    }

    /** D7: list hearings, every filter optional. */
    @GetMapping
    public List<HearingResponse> list(
            @RequestParam(name = "caseId", required = false) Long caseId,
            @RequestParam(name = "status", required = false) HearingStatus status,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.list(caseId, status, date, currentUser.get());
    }

    /** D7 */
    @GetMapping("/{id}")
    public HearingResponse get(@PathVariable("id") Long id) {
        return service.get(id, currentUser.get());
    }

    /** UC-06 */
    @PostMapping("/{id}/approve")
    public HearingResponse approve(@PathVariable("id") Long id) {
        return service.approve(id, currentUser.get());
    }

    /** UC-07 */
    @PatchMapping("/{id}/reschedule")
    public HearingResponse reschedule(@PathVariable("id") Long id, @Valid @RequestBody RescheduleRequest request) {
        return service.reschedule(id, request, currentUser.get());
    }

    /** UC-07 */
    @PatchMapping("/{id}/adjourn")
    public HearingResponse adjourn(@PathVariable("id") Long id, @Valid @RequestBody AdjournRequest request) {
        return service.adjourn(id, request, currentUser.get());
    }

    /** UC-09 */
    @PostMapping("/{id}/outcome")
    public HearingResponse recordOutcome(@PathVariable("id") Long id,
            @Valid @RequestBody RecordOutcomeRequest request) {
        return service.recordOutcome(id, request, currentUser.get());
    }
}
