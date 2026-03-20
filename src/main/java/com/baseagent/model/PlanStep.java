package com.baseagent.model;

import lombok.*;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanStep {

    private String stepId;
    private String title;
    private String description;
    private String systemId;
    private String action;
    private Map<String, Object> input;
    private Map<String, Object> output;
    private String status;
    private String outputRef;
    private String error;
    private List<InputBinding> inputBindings;
    
    // Dependencies and execution order
    private List<String> dependsOn;
    private int stepIndex;
    private boolean parallelizable;
    
    // Review and approval
    private boolean requiresReview;
    private String reviewReason;
    private String reviewStatus;
    private String approvalId;
    
    // Retry and timeout
    private int maxRetries;
    private int retryCount;
    private int timeoutSeconds;
    
    // Timing
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    
    // Metadata
    private Map<String, Object> metadata;

    // Status constants
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_READY = "ready";
    public static final String STATUS_RUNNING = "running";
    public static final String STATUS_SUCCEEDED = "succeeded";
    public static final String STATUS_FAILED = "failed";
    public static final String STATUS_AWAITING_APPROVAL = "awaiting_approval";
    public static final String STATUS_AWAITING_REVIEW = "awaiting_review";
    public static final String STATUS_SKIPPED = "skipped";
    public static final String STATUS_CANCELLED = "cancelled";
    
    // Review status constants
    public static final String REVIEW_STATUS_PENDING = "pending";
    public static final String REVIEW_STATUS_APPROVED = "approved";
    public static final String REVIEW_STATUS_REJECTED = "rejected";
}
