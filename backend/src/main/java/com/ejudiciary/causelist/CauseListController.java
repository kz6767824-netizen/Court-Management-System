package com.ejudiciary.causelist;

import java.time.LocalDate;
import java.util.List;

import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.ejudiciary.causelist.dto.CauseListResponse;
import com.ejudiciary.causelist.dto.GenerateCauseListRequest;
import com.ejudiciary.security.CurrentUserProvider;

import jakarta.validation.Valid;

/** UC-08. HTTP only: every rule is in CauseListService. */
@RestController
@RequestMapping("/api/cause-lists")
public class CauseListController {

    private final CauseListService service;
    private final CurrentUserProvider currentUser;

    public CauseListController(CauseListService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** Creates (or regenerates, while unpublished) the cause list preview for a date. */
    @PostMapping
    public ResponseEntity<CauseListResponse> generate(@Valid @RequestBody GenerateCauseListRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.generate(request.date(), currentUser.get()));
    }

    @PostMapping("/{id}/publish")
    public CauseListResponse publish(@PathVariable("id") Long id) {
        return service.publish(id, currentUser.get());
    }

    /** A clerk sees every list of the date; every other role sees the published one only. */
    @GetMapping
    public List<CauseListResponse> byDate(
            @RequestParam("date") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.byDate(date, currentUser.get());
    }
}
