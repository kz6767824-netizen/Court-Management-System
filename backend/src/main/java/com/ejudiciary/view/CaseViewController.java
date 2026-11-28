package com.ejudiciary.view;

import java.util.List;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

import com.ejudiciary.cases.CaseSearchCriteria;
import com.ejudiciary.cases.CaseService;
import com.ejudiciary.cases.dto.CaseSummaryResponse;
import com.ejudiciary.security.CurrentUserProvider;
import com.ejudiciary.view.dto.CaseProgressResponse;
import com.ejudiciary.view.dto.CaseProgressResponse.HistoryView;

/** UC-03 (open a case), UC-10 (progress and history), UC-11 (my / assigned cases). Read-only. */
@RestController
public class CaseViewController {

    private final CaseViewService viewService;
    private final CaseService caseService;
    private final CurrentUserProvider currentUser;

    public CaseViewController(CaseViewService viewService, CaseService caseService,
            CurrentUserProvider currentUser) {
        this.viewService = viewService;
        this.caseService = caseService;
        this.currentUser = currentUser;
    }

    @GetMapping("/api/cases/{id}")
    public CaseProgressResponse get(@PathVariable("id") Long id) {
        return viewService.progress(id, currentUser.get());
    }

    @GetMapping("/api/cases/{id}/progress")
    public CaseProgressResponse progress(@PathVariable("id") Long id) {
        return viewService.progress(id, currentUser.get());
    }

    @GetMapping("/api/cases/{id}/history")
    public List<HistoryView> history(@PathVariable("id") Long id) {
        return viewService.history(id, currentUser.get());
    }

    /** Cases the caller is allowed to see: assigned (judge), representing (lawyer), own (litigant), all (admin, clerk). */
    @GetMapping("/api/me/cases")
    public List<CaseSummaryResponse> myCases() {
        return caseService.search(CaseSearchCriteria.none(), currentUser.get());
    }
}
