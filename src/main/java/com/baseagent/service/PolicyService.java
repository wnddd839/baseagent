package com.baseagent.service;

import com.baseagent.model.SystemManifest;
import lombok.*;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

@Service
@Slf4j
public class PolicyService {

    @Value("${agent.default-risk-threshold:high}")
    private String riskThreshold;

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

        // Medium risk requires approval if threshold is low
        if (SystemManifest.RISK_MEDIUM.equals(riskLevel)) {
            return "low".equalsIgnoreCase(riskThreshold) || "medium".equalsIgnoreCase(riskThreshold);
        }

        // Low risk requires approval if threshold is low
        return "low".equalsIgnoreCase(riskThreshold);
    }

    public boolean requiresOutputReview(SystemManifest system) {
        return system != null && system.isOutputReviewRequired();
    }

    public boolean isAllowed(SystemManifest system) {
        // Add deny list check here if needed
        return true;
    }
}
