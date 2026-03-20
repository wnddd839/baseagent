package com.baseagent.model;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "execution_events", indexes = {
    @Index(name = "idx_event_run_id", columnList = "run_id"),
    @Index(name = "idx_event_timestamp", columnList = "timestamp")
})
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecutionEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", unique = true, nullable = false)
    private String eventId;

    @Column(name = "run_id", nullable = false)
    private String runId;

    @Column(name = "step_id")
    private String stepId;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "event_data", columnDefinition = "TEXT")
    private String eventData;

    @Column(name = "timestamp", nullable = false)
    private LocalDateTime timestamp;

    @Column(name = "severity")
    @Builder.Default
    private String severity = "INFO";

    @PrePersist
    protected void onCreate() {
        if (timestamp == null) {
            timestamp = LocalDateTime.now();
        }
    }

    // Event type constants
    public static final String EVENT_RUN_CREATED = "RUN_CREATED";
    public static final String EVENT_RUN_STARTED = "RUN_STARTED";
    public static final String EVENT_RUN_COMPLETED = "RUN_COMPLETED";
    public static final String EVENT_RUN_FAILED = "RUN_FAILED";
    public static final String EVENT_RUN_APPROVED = "RUN_APPROVED";
    public static final String EVENT_RUN_REJECTED = "RUN_REJECTED";
    public static final String EVENT_RUN_RESUMED = "RUN_RESUMED";
    
    public static final String EVENT_PLAN_CREATED = "PLAN_CREATED";
    public static final String EVENT_PLAN_STARTED = "PLAN_STARTED";
    public static final String EVENT_PLAN_COMPLETED = "PLAN_COMPLETED";
    public static final String EVENT_PLAN_FAILED = "PLAN_FAILED";
    
    public static final String EVENT_STEP_STARTED = "STEP_STARTED";
    public static final String EVENT_STEP_COMPLETED = "STEP_COMPLETED";
    public static final String EVENT_STEP_FAILED = "STEP_FAILED";
    public static final String EVENT_STEP_AWAITING_APPROVAL = "STEP_AWAITING_APPROVAL";
    
    public static final String EVENT_EXECUTION_STARTED = "EXECUTION_STARTED";
    public static final String EVENT_EXECUTION_COMPLETED = "EXECUTION_COMPLETED";
    public static final String EVENT_EXECUTION_FAILED = "EXECUTION_FAILED";
    
    // Severity constants
    public static final String SEVERITY_INFO = "INFO";
    public static final String SEVERITY_WARNING = "WARNING";
    public static final String SEVERITY_ERROR = "ERROR";
    public static final String SEVERITY_DEBUG = "DEBUG";
}