package com.ejudiciary.assignment;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ejudiciary.assignment.dto.AssignCounselRequest;
import com.ejudiciary.assignment.dto.AssignJudgeRequest;
import com.ejudiciary.security.CurrentUserProvider;

import jakarta.validation.Valid;

/** UC-04. HTTP only: all rules are in AssignmentService. */
@RestController
@RequestMapping("/api/cases/{id}/assignments")
public class AssignmentController {

    private final AssignmentService service;
    private final CurrentUserProvider currentUser;

    public AssignmentController(AssignmentService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    /** UC-04: assign (or replace) the judge of a case. */
    @PostMapping("/judge")
    public ResponseEntity<Void> assignJudge(@PathVariable("id") Long id,
            @Valid @RequestBody AssignJudgeRequest request) {
        service.assignJudge(id, request, currentUser.get());
        return ResponseEntity.noContent().build();
    }

    /** UC-04: assign (or replace) the lawyer of one party. */
    @PostMapping("/counsel")
    public ResponseEntity<Void> assignCounsel(@PathVariable("id") Long id,
            @Valid @RequestBody AssignCounselRequest request) {
        service.assignCounsel(id, request, currentUser.get());
        return ResponseEntity.noContent().build();
    }
}
