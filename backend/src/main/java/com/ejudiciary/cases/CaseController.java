package com.ejudiciary.cases;

import java.time.LocalDate;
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

import com.ejudiciary.cases.dto.CaseSummaryResponse;
import com.ejudiciary.cases.dto.RegisterCaseRequest;
import com.ejudiciary.cases.dto.StatusChangeRequest;
import com.ejudiciary.domain.CaseStatus;
import com.ejudiciary.security.CurrentUserProvider;

import jakarta.validation.Valid;

/** UC-02, UC-03, UC-05. HTTP only: all rules are in CaseService. */
@RestController
@RequestMapping("/api/cases")
public class CaseController {

    private final CaseService service;
    private final CurrentUserProvider currentUser;

    public CaseController(CaseService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** UC-02 */
    @PostMapping
    public ResponseEntity<CaseSummaryResponse> register(@Valid @RequestBody RegisterCaseRequest request) {
        CaseSummaryResponse created = service.register(request, currentUser.get());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    /** UC-03 */
    @GetMapping
    public List<CaseSummaryResponse> search(
            @RequestParam(name = "caseNumber", required = false) String caseNumber,
            @RequestParam(name = "caseType", required = false) String caseType,
            @RequestParam(name = "status", required = false) CaseStatus status,
            @RequestParam(name = "party", required = false) String party,
            @RequestParam(name = "from", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(name = "to", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        var criteria = new CaseSearchCriteria(caseNumber, caseType, status, party, from, to);
        return service.search(criteria, currentUser.get());
    }

    /** UC-05 */
    @GetMapping("/{id}/allowed-transitions")
    public List<CaseStatus> allowedTransitions(@PathVariable("id") Long id) {
        return service.allowedTransitions(id, currentUser.get());
    }

    /** UC-05 */
    @PatchMapping("/{id}/status")
    public CaseSummaryResponse changeStatus(@PathVariable("id") Long id,
            @Valid @RequestBody StatusChangeRequest request) {
        return service.changeStatus(id, request, currentUser.get());
    }
}
