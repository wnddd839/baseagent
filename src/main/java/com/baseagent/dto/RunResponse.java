package com.baseagent.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RunResponse {

    private String runId;
    private String status;
    private String outcome;
    private String selectedSystem;
    private String systemIds;
    private String pendingApprovalId;
    private String currentStep;
    private String artifactRefs;
    private String message;
    private String errorCode;

    public static RunResponse fromRunRecord(com.baseagent.model.RunRecord record) {
        if (record == null) {
            return RunResponse.builder()
                    .errorCode("RECORD_NOT_FOUND")
                    .message("Run record not found")
                    .build();
        }
        return RunResponse.builder()
                .runId(record.getRunId())
                .status(record.getStatus())
                .outcome(record.getOutcome())
                .selectedSystem(record.getSelectedSystem())
                .systemIds(record.getSystemIds())
                .pendingApprovalId(record.getPendingApprovalId())
                .currentStep(record.getCurrentStep())
                .artifactRefs(record.getArtifactRefs())
                .build();
    }

    public static RunResponse fromRunRecord(com.baseagent.model.RunRecord record, String message) {
        if (record == null) {
            return RunResponse.builder()
                    .errorCode("RECORD_NOT_FOUND")
                    .message("Run record not found")
                    .build();
        }
        return RunResponse.builder()
                .runId(record.getRunId())
                .status(record.getStatus())
                .outcome(record.getOutcome())
                .selectedSystem(record.getSelectedSystem())
                .systemIds(record.getSystemIds())
                .pendingApprovalId(record.getPendingApprovalId())
                .currentStep(record.getCurrentStep())
                .artifactRefs(record.getArtifactRefs())
                .message(message)
                .build();
    }
}
