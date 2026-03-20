package com.baseagent.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "checkpoints", indexes = {
    @Index(name = "idx_checkpoint_run_id", columnList = "run_id"),
    @Index(name = "idx_checkpoint_run_step", columnList = "run_id, step_id", unique = true)
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Checkpoint {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "run_id", nullable = false)
    private String runId;

    @Column(name = "step_id", nullable = false)
    private String stepId;

    @Column(name = "step_index", nullable = false)
    private int stepIndex;

    @Column(name = "step_status", nullable = false)
    private String stepStatus;

    @Column(name = "step_output", columnDefinition = "TEXT")
    private String stepOutput;

    @Column(name = "step_input", columnDefinition = "TEXT")
    private String stepInput;

    @Column(name = "execution_context", columnDefinition = "TEXT")
    private String executionContext;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "checkpoint_hash", unique = true)
    private String checkpointHash;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
    }

    public static final String STATUS_CHECKPOINTED = "checkpointed";
}
