package com.ejudiciary.domain.repository;

import java.util.Optional;

import com.ejudiciary.domain.NumberSequence;
import com.ejudiciary.domain.NumberSequenceId;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NumberSequenceRepository extends JpaRepository<NumberSequence, NumberSequenceId> {

    /** SELECT ... FOR UPDATE: other transactions wait here until the lock holder commits or rolls back. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from NumberSequence s where s.id.seqPrefix = :prefix and s.id.seqYear = :year")
    Optional<NumberSequence> findForUpdate(@Param("prefix") String prefix, @Param("year") int year);
}
