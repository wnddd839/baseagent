package com.baseagent.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;
import java.util.Map;

@Entity
@Table(name = "execution_plans")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecutionPlan {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "plan_id", unique = true, nullable = false)
    private String planId;

    @Column(name = "run_id", nullable = false)
    private String runId;

    @Column(name = "goal", columnDefinition = "TEXT")
    private String goal;

    @Column(name = "plan_json", columnDefinition = "TEXT")
    private String planJson;

    @Column(nullable = false)
    private String status;

    @Column(name = "planner_name")
    private String plannerName;

    @Column(name = "planner_version")
    private String plannerVersion;

    @Column(name = "integration_mode")
    private String integrationMode;

    @Column(name = "total_steps")
    private Integer totalSteps;

    @Column(name = "completed_steps")
    @Builder.Default
    private Integer completedSteps = 0;

    @Column(name = "failed_steps")
    @Builder.Default
    private Integer failedSteps = 0;

    @Column(name = "metadata", columnDefinition = "TEXT")
    private String metadataJson;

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
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_RUNNING = "running";
    public static final String STATUS_COMPLETED = "completed";
    public static final String STATUS_FAILED = "failed";
    public static final String STATUS_CANCELLED = "cancelled";

    // Integration mode constants
    public static final String INTEGRATION_MODE_SINGLE_SYSTEM = "single_system";
    public static final String INTEGRATION_MODE_MULTI_SYSTEM = "multi_system";
}
