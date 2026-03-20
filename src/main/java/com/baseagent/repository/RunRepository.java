package com.baseagent.repository;

import com.baseagent.model.RunRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface RunRepository extends JpaRepository<RunRecord, Long> {

    Optional<RunRecord> findByRunId(String runId);

    List<RunRecord> findAllByOrderByCreatedAtDesc();

    List<RunRecord> findAllByOrderByCreatedAtDesc(org.springframework.data.domain.Pageable pageable);

    Optional<RunRecord> findByPendingApprovalId(String approvalId);

    boolean existsByRunId(String runId);
}
