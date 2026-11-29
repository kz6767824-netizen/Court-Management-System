package com.ejudiciary.hearing;

import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

import com.ejudiciary.domain.Hearing;

/** Dynamic hearing list (UC-06/07/09): every filter is optional, so a Specification is used. */
public interface HearingSearchRepository extends Repository<Hearing, Long>, JpaSpecificationExecutor<Hearing> {
}
