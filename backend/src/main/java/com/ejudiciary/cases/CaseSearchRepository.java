package com.ejudiciary.cases;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

import com.ejudiciary.domain.CourtCase;

/** Dynamic search for UC-03 (filters are optional, so a Specification is used instead of fixed query methods). */
public interface CaseSearchRepository extends Repository<CourtCase, Long>, JpaSpecificationExecutor<CourtCase> {
}
