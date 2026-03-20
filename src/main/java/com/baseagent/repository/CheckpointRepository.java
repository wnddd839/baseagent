package com.baseagent.repository;

import com.baseagent.model.Checkpoint;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CheckpointRepository extends JpaRepository<Checkpoint, Long> {

    List<Checkpoint> findByRunIdOrderByStepIndexAsc(String runId);

    Optional<Checkpoint> findFirstByRunIdOrderByStepIndexDesc(String runId);

    Optional<Checkpoint> findByRunIdAndStepId(String runId, String stepId);

    boolean existsByCheckpointHash(String checkpointHash);

    void deleteByRunId(String runId);
}
