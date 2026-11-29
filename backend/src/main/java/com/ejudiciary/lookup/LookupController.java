package com.ejudiciary.lookup;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ejudiciary.lookup.dto.LookupItem;
import com.ejudiciary.security.CurrentUserProvider;

/** GET /api/lookup/{judges|lawyers|litigants} (ADMIN, CLERK). HTTP only. */
@RestController
@RequestMapping("/api/lookup")
public class LookupController {

    private final LookupService service;
    private final CurrentUserProvider currentUser;

    public LookupController(LookupService service, CurrentUserProvider currentUser) {
        this.service = service;
        this.currentUser = currentUser;
    }

    @GetMapping("/judges")
    public List<LookupItem> judges() {
        return service.judges(currentUser.get());
    }

    @GetMapping("/lawyers")
    public List<LookupItem> lawyers() {
        return service.lawyers(currentUser.get());
    }

    @GetMapping("/litigants")
    public List<LookupItem> litigants() {
        return service.litigants(currentUser.get());
    }
}
