package com.baseagent.service;

import com.baseagent.model.PlanStep;
import com.baseagent.model.RunRecord;
import com.baseagent.model.SystemManifest;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@Slf4j
public class EnhancedPolicyService {

    @Value("${agent.default-risk-threshold:high}")
    private String riskThreshold;

    @Value("${agent.auto-approve-low-risk:false}")
    private boolean autoApproveLowRisk;

    @Value("${agent.require-review-for-sensitive-actions:true}")
    private boolean requireReviewForSensitiveActions;

    // Sensitive actions that always require review
    private static final Set<String> SENSITIVE_ACTIONS = Set.of(
        "delete", "remove", "destroy", "purge", "truncate",
        "modify", "update", "alter", "change",
        "execute", "run", "start", "stop", "restart",
        "deploy", "publish", "release"
    );

    // High-risk keywords that trigger review
    private static final Set<String> HIGH_RISK_KEYWORDS = Set.of(
        "production", "prod", "live", "critical", "important",
        "financial", "payment", "transaction", "money",
        "user", "customer", "personal", "private", "sensitive",
        "admin", "root", "sudo", "privilege", "permission"
    );

    public boolean requiresApproval(SystemManifest system) {
        if (system == null) {
            return false;
        }

        String riskLevel = system.getRiskLevel();
        if (riskLevel == null) {
            riskLevel = SystemManifest.RISK_LOW;
        }

        // High risk always requires approval
        if (SystemManifest.RISK_HIGH.equals(riskLevel)) {
            return true;
        }

        // Medium risk requires approval if threshold is low or medium
        if (SystemManifest.RISK_MEDIUM.equals(riskLevel)) {
            return "low".equalsIgnoreCase(riskThreshold) || "medium".equalsIgnoreCase(riskThreshold);
        }

        // Low risk requires approval only if threshold is low and auto-approve is disabled
        return "low".equalsIgnoreCase(riskThreshold) && !autoApproveLowRisk;
    }

    public boolean requiresOutputReview(SystemManifest system) {
        return system != null && system.isOutputReviewRequired();
    }

    public boolean requiresReviewForStep(PlanStep step, SystemManifest system) {
        if (step == null) {
            return false;
        }

        // Check if step already has review requirement set
        if (step.isRequiresReview()) {
            return true;
        }

        // Check system-level output review requirement
        if (system != null && system.isOutputReviewRequired()) {
            return true;
        }

        // Check if action is sensitive
        if (requireReviewForSensitiveActions && isSensitiveAction(step.getAction())) {
            log.debug("Step {} requires review due to sensitive action: {}", step.getStepId(), step.getAction());
            return true;
        }

        // Check if input contains high-risk keywords
        if (containsHighRiskKeywords(step.getInput())) {
            log.debug("Step {} requires review due to high-risk keywords in input", step.getStepId());
            return true;
        }

        // Check system risk level
        if (system != null) {
            String riskLevel = system.getRiskLevel();
            if (SystemManifest.RISK_HIGH.equals(riskLevel)) {
                return true;
            }
            
            if (SystemManifest.RISK_MEDIUM.equals(riskLevel) && 
                ("low".equalsIgnoreCase(riskThreshold) || "medium".equalsIgnoreCase(riskThreshold))) {
                return true;
            }
        }

        return false;
    }

    private boolean isSensitiveAction(String action) {
        if (action == null) {
            return false;
        }
        
        String lowerAction = action.toLowerCase();
        return SENSITIVE_ACTIONS.stream().anyMatch(lowerAction::contains);
    }

    private boolean containsHighRiskKeywords(Map<String, Object> input) {
        if (input == null) {
            return false;
        }

        for (Object value : input.values()) {
            if (value instanceof String) {
                String lowerValue = ((String) value).toLowerCase();
                if (HIGH_RISK_KEYWORDS.stream().anyMatch(lowerValue::contains)) {
                    return true;
                }
            } else if (value instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> nestedMap = (Map<String, Object>) value;
                if (containsHighRiskKeywords(nestedMap)) {
                    return true;
                }
            }
        }
        
        return false;
    }

    public String getReviewReason(PlanStep step, SystemManifest system) {
        if (step == null) {
            return "Step requires review";
        }

        // If step already has a review reason, use it
        if (step.getReviewReason() != null && !step.getReviewReason().isEmpty()) {
            return step.getReviewReason();
        }

        // Generate reason based on policy
        List<String> reasons = new ArrayList<>();

        if (system != null && system.isOutputReviewRequired()) {
            reasons.add("System requires output review");
        }

        if (isSensitiveAction(step.getAction())) {
            reasons.add("Sensitive action: " + step.getAction());
        }

        if (containsHighRiskKeywords(step.getInput())) {
            reasons.add("High-risk keywords detected in input");
        }

        if (system != null && SystemManifest.RISK_HIGH.equals(system.getRiskLevel())) {
            reasons.add("High-risk system");
        }

        if (reasons.isEmpty()) {
            reasons.add("Policy requires review");
        }

        return String.join("; ", reasons);
    }

    public boolean isAllowed(SystemManifest system) {
        // Add deny list check here if needed
        if (system == null) {
            return false;
        }

        // Check if system is in deny list (could be configured via properties)
        // For now, allow all systems
        return true;
    }

    public boolean canResume(RunRecord record) {
        if (record == null) {
            return false;
        }

        String status = record.getStatus();
        
        // Can resume from failed or paused states
        return RunRecord.STATUS_FAILED.equals(status) || 
               RunRecord.STATUS_PAUSED.equals(status);
    }

    public boolean canCancel(RunRecord record) {
        if (record == null) {
            return false;
        }

        String status = record.getStatus();
        
        // Can cancel from running, paused, or awaiting states
        return RunRecord.STATUS_RUNNING.equals(status) ||
               RunRecord.STATUS_PAUSED.equals(status) ||
               RunRecord.STATUS_AWAITING_APPROVAL.equals(status) ||
               RunRecord.STATUS_AWAITING_REVIEW.equals(status);
    }

    public boolean canPause(RunRecord record) {
        if (record == null) {
            return false;
        }

        String status = record.getStatus();
        
        // Can only pause running state
        return RunRecord.STATUS_RUNNING.equals(status);
    }

    public Map<String, Object> getPolicyInfo(SystemManifest system) {
        Map<String, Object> info = new HashMap<>();
        
        info.put("riskThreshold", riskThreshold);
        info.put("autoApproveLowRisk", autoApproveLowRisk);
        info.put("requireReviewForSensitiveActions", requireReviewForSensitiveActions);
        
        if (system != null) {
            info.put("systemRiskLevel", system.getRiskLevel());
            info.put("requiresApproval", requiresApproval(system));
            info.put("requiresOutputReview", requiresOutputReview(system));
            info.put("isAllowed", isAllowed(system));
        }
        
        return info;
    }
}