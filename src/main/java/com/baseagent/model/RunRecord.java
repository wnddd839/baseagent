package com.baseagent.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "run_records")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version")
    private Long version;

    @Column(name = "run_id", unique = true, nullable = false)
    private String runId;

    @Column(name = "user_input", columnDefinition = "TEXT")
    private String userInput;

    @Column(nullable = false)
    private String status;

    @Column(name = "current_step")
    private String currentStep;

    @Column(name = "current_step_index")
    @Builder.Default
    private int currentStepIndex = 0;

    @Column(name = "total_steps")
    @Builder.Default
    private int totalSteps = 0;

    @Column(name = "selected_system")
    private String selectedSystem;

    @Column(name = "system_ids", columnDefinition = "TEXT")
    private String systemIds;

    @Column(name = "pending_approval_id")
    private String pendingApprovalId;

    @Column(columnDefinition = "TEXT")
    private String outcome;

    @Column(name = "artifact_refs", columnDefinition = "TEXT")
    private String artifactRefs;

    @Column(name = "plan_id")
    private String planId;

    @Column(name = "execution_context", columnDefinition = "TEXT")
    private String executionContext;

    @Column(name = "resume_count")
    @Builder.Default
    private int resumeCount = 0;

    @Column(name = "retry_count")
    @Builder.Default
    private int retryCount = 0;

    @Column(name = "max_retries")
    @Builder.Default
    private int maxRetries = 3;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @PrePersist
    protected void onCreate() {
        createdAt = LocalDateTime.now();
        updatedAt = LocalDateTime.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = LocalDateTime.now();
    }

    // Status constants
    public static final String STATUS_CREATED = "created";
    public static final String STATUS_PLANNING = "planning";
    public static final String STATUS_PLANNED = "planned";
    public static final String STATUS_RUNNING = "running";
    public static final String STATUS_PAUSED = "paused";
    public static final String STATUS_SUCCEEDED = "succeeded";
    public static final String STATUS_FAILED = "failed";
    public static final String STATUS_AWAITING_APPROVAL = "awaiting_approval";
    public static final String STATUS_AWAITING_REVIEW = "awaiting_review";
    public static final String STATUS_CANCELLED = "cancelled";

    // Outcome constants
    public static final String OUTCOME_SELECTED = "selected";
    public static final String OUTCOME_MULTI_SYSTEM = "multi_system";
    public static final String OUTCOME_AMBIGUOUS = "ambiguous";
    public static final String OUTCOME_DENIED = "denied";
    public static final String OUTCOME_NO_MATCH = "no_match";
    public static final String OUTCOME_COMPLETED = "completed";
    public static final String OUTCOME_PARTIAL = "partial";
}
