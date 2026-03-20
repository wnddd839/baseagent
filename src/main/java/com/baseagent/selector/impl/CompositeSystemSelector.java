package com.baseagent.selector.impl;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.SystemSelector;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Composite system selector that coordinates multiple selectors with fallback
 */
@Component
@Slf4j
public class CompositeSystemSelector implements SystemSelector {

    private final LLMSystemSelector llmSelector;
    private final RuleBasedSystemSelector ruleBasedSelector;
    private final CachingSystemSelector cachingSelector;

    @Value("${selector.fallback-enabled:true}")
    private boolean fallbackEnabled;

    @Autowired
    public CompositeSystemSelector(
            LLMSystemSelector llmSelector,
            RuleBasedSystemSelector ruleBasedSelector,
            CachingSystemSelector cachingSelector) {
        this.llmSelector = llmSelector;
        this.ruleBasedSelector = ruleBasedSelector;
        this.cachingSelector = cachingSelector;
    }

    @Override
    public SelectorResponse select(SelectorRequest request) {
        // Try LLM selector first if semantic is enabled
        if (request.isSemanticEnabled() && llmSelector.supportsSemantic()) {
            try {
                SelectorResponse llmResponse = llmSelector.select(request);
                if (llmResponse != null && llmResponse.isSuccessful()) {
                    log.info("LLM selector succeeded: {}", llmResponse.getSelectedSystem().getId());
                    return llmResponse;
                }

                // LLM returned candidates (low confidence)
                if (llmResponse != null && !llmResponse.getCandidates().isEmpty()) {
                    log.info("LLM returned candidates: {}", llmResponse.getCandidates().size());
                    return llmResponse;
                }

                // LLM returned null (failed)
                if (llmResponse == null && fallbackEnabled) {
                    log.info("LLM selector failed, falling back to rule-based");
                    return fallbackToRuleBased(request);
                }

            } catch (Exception e) {
                log.warn("LLM selector exception: {}", e.getMessage());
                if (fallbackEnabled) {
                    return fallbackToRuleBased(request);
                }
            }
        }

        // Use rule-based selector directly
        log.info("Using rule-based selector");
        return ruleBasedSelector.select(request);
    }

    private SelectorResponse fallbackToRuleBased(SelectorRequest request) {
        SelectorResponse response = ruleBasedSelector.select(request);
        if (response != null) {
            return SelectorResponse.builder()
                    .selectedSystem(response.getSelectedSystem())
                    .candidates(response.getCandidates())
                    .confidence(response.getConfidence())
                    .method(response.getMethod())
                    .fallbackUsed(true)
                    .build();
        }
        return response;
    }

    @Override
    public List<SystemManifest> preFilter(List<SystemManifest> systems, SelectorRequest request) {
        return ruleBasedSelector.preFilter(systems, request);
    }

    @Override
    public boolean supportsSemantic() {
        return llmSelector.supportsSemantic();
    }

    @Override
    public int getPriority() {
        return 0; // Top priority - this is the main entry point
    }

    /**
     * Get the wrapped caching selector for external use
     */
    public SystemSelector getCachingSelector() {
        return cachingSelector;
    }
}
