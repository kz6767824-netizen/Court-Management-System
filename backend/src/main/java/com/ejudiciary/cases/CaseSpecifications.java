package com.ejudiciary.cases;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.domain.Specification;

import com.ejudiciary.domain.CaseParty;
import com.ejudiciary.domain.CourtCase;

import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;

/** Builds the UC-03 search query from optional filters. */
final class CaseSpecifications {

    private CaseSpecifications() {
    }

    /**
     * @param restrictToIds when not null, only these case ids may be returned (role scoping).
     *                      Must not be empty: callers return early for an empty scope.
     */
    static Specification<CourtCase> matching(CaseSearchCriteria criteria, Collection<Long> restrictToIds) {
        return (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (restrictToIds != null) {
                predicates.add(root.get("id").in(restrictToIds));
            }
            if (hasText(criteria.caseNumber())) {
                predicates.add(cb.like(cb.lower(root.<String>get("caseNumber")),
                        contains(criteria.caseNumber()), '\\'));
            }
            if (hasText(criteria.caseType())) {
                predicates.add(cb.equal(cb.upper(root.<String>get("caseType")),
                        criteria.caseType().trim().toUpperCase()));
            }
            if (criteria.status() != null) {
                predicates.add(cb.equal(root.get("currentStatus"), criteria.status()));
            }
            if (criteria.from() != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.<LocalDate>get("filingDate"), criteria.from()));
            }
            if (criteria.to() != null) {
                predicates.add(cb.lessThanOrEqualTo(root.<LocalDate>get("filingDate"), criteria.to()));
            }
            if (hasText(criteria.party())) {
                Subquery<Long> sub = query.subquery(Long.class);
                Root<CaseParty> party = sub.from(CaseParty.class);
                sub.select(party.<Long>get("id")).where(
                        cb.equal(party.get("courtCase"), root),
                        cb.like(cb.lower(party.get("litigant").<String>get("displayName")),
                                contains(criteria.party()), '\\'));
                predicates.add(cb.exists(sub));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    /** "%text%" in lower case, with LIKE wildcards in the user's text escaped. */
    private static String contains(String text) {
        String escaped = text.trim().toLowerCase()
                .replace("\\", "\\\\")
                .replace("%", "\\%")
                .replace("_", "\\_");
        return "%" + escaped + "%";
    }
}
