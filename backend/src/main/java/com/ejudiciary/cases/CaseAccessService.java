package com.ejudiciary.cases;

import java.util.HashSet;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ejudiciary.common.exception.ForbiddenException;
import com.ejudiciary.common.exception.NotFoundException;
import com.ejudiciary.domain.CourtCase;
import com.ejudiciary.domain.repository.CourtCaseRepository;
import com.ejudiciary.security.CurrentUser;

/**
 * Case access scoping (ARCHITECTURE.md section 6), enforced here and not only in the UI.
 * ADMIN and CLERK see every case. JUDGE: cases they are currently assigned to. LAWYER: cases where they
 * currently represent a party. LITIGANT: cases where they are a party.
 * Other modules (hearing, causelist...) may call requireAccess when they need the same rule.
 */
@Service
@Transactional(readOnly = true)
public class CaseAccessService {

    /** all = true means "every case"; otherwise caseIds lists the visible cases (possibly empty). */
    public record Scope(boolean all, Set<Long> caseIds) {
        public boolean allows(Long caseId) {
            return all || caseIds.contains(caseId);
        }
    }

    private final CourtCaseRepository cases;
    private final CaseScopeRepository scopes;

    public CaseAccessService(CourtCaseRepository cases, CaseScopeRepository scopes) {
        this.cases = cases;
        this.scopes = scopes;
    }

    public Scope scopeOf(CurrentUser user) {
        return switch (user.role()) {
            case ADMIN, CLERK -> new Scope(true, Set.of());
            case JUDGE -> new Scope(false, new HashSet<>(scopes.caseIdsOfJudge(user.userId())));
            case LAWYER -> new Scope(false, new HashSet<>(scopes.caseIdsOfLawyer(user.userId())));
            case LITIGANT -> new Scope(false, new HashSet<>(scopes.caseIdsOfLitigant(user.userId())));
        };
    }

    /**
     * @throws NotFoundException when the case does not exist
     * @throws ForbiddenException when the case is outside the user's scope
     */
    public CourtCase requireAccess(Long caseId, CurrentUser user) {
        CourtCase found = cases.findById(caseId).orElseThrow(() -> new NotFoundException("Case not found"));
        if (!scopeOf(user).allows(caseId)) {
            throw new ForbiddenException("You do not have access to this case");
        }
        return found;
    }
}
