package com.baseagent.selector.dto;

import com.baseagent.model.SystemManifest;
import lombok.*;
import java.util.List;

/**
 * System selector response DTO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SelectorResponse {

    /**
     * Selected system (if confidence >= threshold)
     */
    private SystemManifest selectedSystem;

    /**
     * Candidate systems (sorted by confidence)
     */
    @Builder.Default
    private List<SystemManifest> candidates = List.of();

    /**
     * Confidence score for selected system (0.0 - 1.0)
     */
    @Builder.Default
    private Double confidence = 0.0;

    /**
     * Selection method used
     */
    @Builder.Default
    private SelectionMethod method = SelectionMethod.RULE_BASED;

    /**
     * Whether fallback was used
     */
    @Builder.Default
    private boolean fallbackUsed = false;

    /**
     * Error message if selection failed
     */
    private String errorMessage;

    /**
     * Selection method enum
     */
    public enum SelectionMethod {
        /**
         * LLM-based semantic matching
         */
        LLM_SEMANTIC,
        /**
         * Rule-based keyword matching
         */
        RULE_BASED,
        /**
         * Default fallback (first available system)
         */
        DEFAULT_FALLBACK
    }

    /**
     * Helper method to check if high confidence
     */
    public boolean isHighConfidence(double threshold) {
        return confidence != null && confidence >= threshold;
    }

    /**
     * Helper method to check if selection was successful
     */
    public boolean isSuccessful() {
        return selectedSystem != null && errorMessage == null;
    }

    /**
     * Create success response
     */
    public static SelectorResponse success(SystemManifest selected, Double confidence, SelectionMethod method) {
        return SelectorResponse.builder()
                .selectedSystem(selected)
                .confidence(confidence)
                .method(method)
                .fallbackUsed(false)
                .build();
    }

    /**
     * Create fallback response
     */
    public static SelectorResponse fallback(SystemManifest selected, Double confidence, SelectionMethod method) {
        return SelectorResponse.builder()
                .selectedSystem(selected)
                .confidence(confidence)
                .method(method)
                .fallbackUsed(true)
                .build();
    }

    /**
     * Create candidates response (low confidence)
     */
    public static SelectorResponse candidates(List<SystemManifest> candidates, Double confidence, SelectionMethod method) {
        return SelectorResponse.builder()
                .candidates(candidates)
                .confidence(confidence)
                .method(method)
                .build();
    }

    /**
     * Create error response
     */
    public static SelectorResponse error(String message) {
        return SelectorResponse.builder()
                .errorMessage(message)
                .method(SelectionMethod.DEFAULT_FALLBACK)
                .build();
    }
}
