package com.baseagent.repository;

import com.baseagent.model.ApprovalRequest;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.List;

@Repository
public interface ApprovalRepository extends JpaRepository<ApprovalRequest, Long> {

    Optional<ApprovalRequest> findByApprovalId(String approvalId);

    Optional<ApprovalRequest> findByRunIdAndStatus(String runId, String status);

    List<ApprovalRequest> findAllByStatusOrderByRequestedAtDesc(String status);

    boolean existsByApprovalId(String approvalId);
}
