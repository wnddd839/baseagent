package com.baseagent.service;

import com.baseagent.model.Checkpoint;
import com.baseagent.model.PlanStep;
import com.baseagent.repository.CheckpointRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Service
@Slf4j
public class CheckpointService {

    @Autowired
    private CheckpointRepository checkpointRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public Checkpoint saveCheckpoint(String runId, PlanStep step, Map<String, Object> executionContext) {
        String hash = generateCheckpointHash(runId, step.getStepId());

        if (checkpointRepository.existsByCheckpointHash(hash)) {
            log.info("Checkpoint already exists, skipping: runId={}, stepId={}", runId, step.getStepId());
            return checkpointRepository.findByRunIdAndStepId(runId, step.getStepId())
                .orElseThrow(() -> new IllegalStateException("Checkpoint not found: " + runId + ":" + step.getStepId()));
        }

        // Extract stepIndex if available, otherwise use 0 as default
        int stepIndex = extractStepIndex(step);

        Checkpoint checkpoint = Checkpoint.builder()
                .runId(runId)
                .stepId(step.getStepId())
                .stepIndex(stepIndex)
                .stepStatus(step.getStatus())
                .stepInput(serializeToJson(step.getInput()))
                .stepOutput(serializeToJson(step.getOutputRef()))
                .executionContext(serializeToJson(executionContext))
                .checkpointHash(hash)
                .build();

        return checkpointRepository.save(checkpoint);
    }

    public Optional<Checkpoint> getLastCheckpoint(String runId) {
        return checkpointRepository.findFirstByRunIdOrderByStepIndexDesc(runId);
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> restoreContext(Checkpoint checkpoint) {
        try {
            return objectMapper.readValue(checkpoint.getExecutionContext(), Map.class);
        } catch (Exception e) {
            log.error("Failed to restore context from checkpoint: {}", e.getMessage());
            return new HashMap<>();
        }
    }

    public List<Checkpoint> getCheckpointsByRunId(String runId) {
        return checkpointRepository.findByRunIdOrderByStepIndexAsc(runId);
    }

    private int extractStepIndex(PlanStep step) {
        // Try to extract stepIndex from input map if available
        if (step.getInput() != null && step.getInput().containsKey("stepIndex")) {
            Object indexObj = step.getInput().get("stepIndex");
            if (indexObj instanceof Number) {
                return ((Number) indexObj).intValue();
            }
        }
        return 0;
    }

    private String generateCheckpointHash(String runId, String stepId) {
        return DigestUtils.md5Hex(runId + ":" + stepId);
    }

    private String serializeToJson(Object obj) {
        try {
            return obj != null ? objectMapper.writeValueAsString(obj) : null;
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize to JSON: {}", e.getMessage());
            return null;
        }
    }
}
