package com.baseagent.repository;

import com.baseagent.model.ExecutionPlan;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface PlanRepository extends JpaRepository<ExecutionPlan, Long> {

    Optional<ExecutionPlan> findByPlanId(String planId);

    Optional<ExecutionPlan> findByRunId(String runId);

    boolean existsByPlanId(String planId);
}
