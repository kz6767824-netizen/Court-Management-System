package com.ejudiciary.cases;

import java.util.List;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.ejudiciary.domain.CourtCase;

/**
 * Which cases a user is connected to (ARCHITECTURE.md section 6).
 * Kept in the cases module so it does not touch the shared domain repositories.
 */
public interface CaseScopeRepository extends Repository<CourtCase, Long> {

    /** Cases where the user is the current judge. */
    @Query("select ja.courtCase.id from JudgeAssignment ja where ja.judge.id = :userId and ja.endedOn is null")
    List<Long> caseIdsOfJudge(@Param("userId") Long userId);

    /** Cases where the user currently represents at least one party. */
    @Query("select distinct lr.caseParty.courtCase.id from LegalRepresentation lr "
            + "where lr.lawyer.id = :userId and lr.endsOn is null")
    List<Long> caseIdsOfLawyer(@Param("userId") Long userId);

    /** Cases where the user is a party. */
    @Query("select distinct cp.courtCase.id from CaseParty cp where cp.litigant.id = :userId")
    List<Long> caseIdsOfLitigant(@Param("userId") Long userId);
}
