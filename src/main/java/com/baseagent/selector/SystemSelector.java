package com.baseagent.selector;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import java.util.List;

/**
 * System selector interface for matching user input to appropriate systems
 */
public interface SystemSelector {

    /**
     * Select the best matching system for the given request
     *
     * @param request selector request containing user input and optional filters
     * @return selector response with selected system, candidates, and confidence
     */
    SelectorResponse select(SelectorRequest request);

    /**
     * Pre-filter systems using rules (keyword matching, risk level, etc.)
     *
     * @param systems list of all available systems
     * @param request selector request with filters
     * @return pre-filtered list of systems
     */
    default List<SystemManifest> preFilter(List<SystemManifest> systems, SelectorRequest request) {
        return systems;
    }

    /**
     * Check if this selector supports semantic (LLM) matching
     *
     * @return true if LLM matching is supported
     */
    default boolean supportsSemantic() {
        return false;
    }

    /**
     * Get selector priority (lower = higher priority)
     *
     * @return priority value
     */
    default int getPriority() {
        return 100;
    }
}
