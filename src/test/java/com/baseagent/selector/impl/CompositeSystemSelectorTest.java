package com.baseagent.selector.impl;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.SystemSelector;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * CompositeSystemSelector 单元测试
 */
class CompositeSystemSelectorTest {

    @Mock
    private LLMSystemSelector llmSelector;

    @Mock
    private RuleBasedSystemSelector ruleBasedSelector;

    @Mock
    private CachingSystemSelector cachingSelector;

    private CompositeSystemSelector compositeSelector;

    private SystemManifest createSystem(String id, String name) {
        return SystemManifest.builder()
                .id(id)
                .name(name)
                .keywords(Arrays.asList("test"))
                .build();
    }

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
        compositeSelector = new CompositeSystemSelector(llmSelector, ruleBasedSelector, cachingSelector);
        ReflectionTestUtils.setField(compositeSelector, "fallbackEnabled", true);
    }

    @Nested
    @DisplayName("基本功能测试")
    class BasicFunctionTests {

        @Test
        @DisplayName("应返回优先级 0")
        void shouldReturnPriority0() {
            assertEquals(0, compositeSelector.getPriority());
        }

        @Test
        @DisplayName("supportsSemantic 应委托给 LLM 选择器")
        void shouldDelegateSupportsSemantic() {
            when(llmSelector.supportsSemantic()).thenReturn(true);

            assertTrue(compositeSelector.supportsSemantic());
            verify(llmSelector, times(1)).supportsSemantic();
        }
    }

    @Nested
    @DisplayName("LLM 选择成功测试")
    class LlmSelectionSuccessTests {

        @Test
        @DisplayName("语义启用且 LLM 成功时应返回 LLM 结果")
        void shouldReturnLlmResultWhenSemanticEnabledAndSuccessful() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse llmResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.LLM_SEMANTIC);

            when(llmSelector.supportsSemantic()).thenReturn(true);
            when(llmSelector.select(any(SelectorRequest.class))).thenReturn(llmResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .semanticEnabled(true)
                    .build();

            SelectorResponse response = compositeSelector.select(request);

            assertNotNull(response);
            assertEquals("sys1", response.getSelectedSystem().getId());
            assertEquals(SelectorResponse.SelectionMethod.LLM_SEMANTIC, response.getMethod());
            verify(ruleBasedSelector, never()).select(any(SelectorRequest.class));
        }

        @Test
        @DisplayName("LLM 返回候选时应返回候选")
        void shouldReturnCandidatesWhenLlmReturnsCandidates() {
            SystemManifest sys1 = createSystem("sys1", "System 1");
            SystemManifest sys2 = createSystem("sys2", "System 2");
            SelectorResponse llmResponse = SelectorResponse.candidates(
                    Arrays.asList(sys1, sys2),
                    0.5,
                    SelectorResponse.SelectionMethod.LLM_SEMANTIC
            );

            when(llmSelector.supportsSemantic()).thenReturn(true);
            when(llmSelector.select(any(SelectorRequest.class))).thenReturn(llmResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .semanticEnabled(true)
                    .build();

            SelectorResponse response = compositeSelector.select(request);

            assertNotNull(response);
            assertEquals(2, response.getCandidates().size());
        }
    }

    @Nested
    @DisplayName("回退逻辑测试")
    class FallbackTests {

        @Test
        @DisplayName("LLM 返回 null 时应回退到规则选择器")
        void shouldFallbackToRuleBasedWhenLlmReturnsNull() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse ruleResponse = SelectorResponse.success(system, 0.7, SelectorResponse.SelectionMethod.RULE_BASED);

            when(llmSelector.supportsSemantic()).thenReturn(true);
            when(llmSelector.select(any(SelectorRequest.class))).thenReturn(null);
            when(ruleBasedSelector.select(any(SelectorRequest.class))).thenReturn(ruleResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .semanticEnabled(true)
                    .build();

            SelectorResponse response = compositeSelector.select(request);

            assertNotNull(response);
            assertEquals("sys1", response.getSelectedSystem().getId());
            assertTrue(response.isFallbackUsed());
            verify(ruleBasedSelector, times(1)).select(any(SelectorRequest.class));
        }

        @Test
        @DisplayName("LLM 异常时应回退到规则选择器")
        void shouldFallbackToRuleBasedWhenLlmThrowsException() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse ruleResponse = SelectorResponse.success(system, 0.7, SelectorResponse.SelectionMethod.RULE_BASED);

            when(llmSelector.supportsSemantic()).thenReturn(true);
            when(llmSelector.select(any(SelectorRequest.class))).thenThrow(new RuntimeException("LLM error"));
            when(ruleBasedSelector.select(any(SelectorRequest.class))).thenReturn(ruleResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .semanticEnabled(true)
                    .build();

            SelectorResponse response = compositeSelector.select(request);

            assertNotNull(response);
            assertTrue(response.isFallbackUsed());
        }

        @Test
        @DisplayName("语义禁用时应使用规则选择器")
        void shouldUseRuleBasedWhenSemanticDisabled() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse ruleResponse = SelectorResponse.success(system, 0.7, SelectorResponse.SelectionMethod.RULE_BASED);

            when(ruleBasedSelector.select(any(SelectorRequest.class))).thenReturn(ruleResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .semanticEnabled(false)
                    .build();

            SelectorResponse response = compositeSelector.select(request);

            assertNotNull(response);
            assertEquals("sys1", response.getSelectedSystem().getId());
            verify(llmSelector, never()).select(any(SelectorRequest.class));
            verify(ruleBasedSelector, times(1)).select(any(SelectorRequest.class));
        }

        @Test
        @DisplayName("fallback 禁用时不应回退")
        void shouldNotFallbackWhenDisabled() {
            ReflectionTestUtils.setField(compositeSelector, "fallbackEnabled", false);

            when(llmSelector.supportsSemantic()).thenReturn(true);
            when(llmSelector.select(any(SelectorRequest.class))).thenReturn(null);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .semanticEnabled(true)
                    .build();

            SelectorResponse response = compositeSelector.select(request);

            // 由于 LLM 返回 null 且 fallback 禁用，应该使用 ruleBasedSelector
            verify(ruleBasedSelector, times(1)).select(any(SelectorRequest.class));
        }
    }

    @Nested
    @DisplayName("预过滤测试")
    class PreFilterTests {

        @Test
        @DisplayName("preFilter 应委托给规则选择器")
        void shouldDelegatePreFilterToRuleBased() {
            SystemManifest system = createSystem("sys1", "System 1");
            when(ruleBasedSelector.preFilter(anyList(), any(SelectorRequest.class)))
                    .thenReturn(Collections.singletonList(system));

            var result = compositeSelector.preFilter(
                    Collections.singletonList(system),
                    SelectorRequest.builder().userInput("test").build()
            );

            assertEquals(1, result.size());
            verify(ruleBasedSelector, times(1)).preFilter(anyList(), any(SelectorRequest.class));
        }
    }

    @Nested
    @DisplayName("缓存选择器测试")
    class CachingSelectorTests {

        @Test
        @DisplayName("getCachingSelector 应返回缓存选择器")
        void shouldReturnCachingSelector() {
            SystemSelector caching = compositeSelector.getCachingSelector();

            assertNotNull(caching);
            assertSame(cachingSelector, caching);
        }
    }
}
