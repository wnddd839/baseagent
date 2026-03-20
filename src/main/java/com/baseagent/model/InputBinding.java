package com.baseagent.model;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InputBinding {

    private String targetField;     // e.g., "email_query.folder"
    private String sourceStepId;    // e.g., "step_1"
    private String sourcePath;      // e.g., "output.emails"
    private String transform;       // e.g., "limit(10)" - optional

    public static InputBinding of(String targetField, String sourceStepId, String sourcePath) {
        return InputBinding.builder()
                .targetField(targetField)
                .sourceStepId(sourceStepId)
                .sourcePath(sourcePath)
                .build();
    }
}
