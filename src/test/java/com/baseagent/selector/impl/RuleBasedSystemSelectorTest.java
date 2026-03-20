package com.baseagent.selector.impl;

import com.baseagent.model.SystemManifest;
import com.baseagent.selector.dto.SelectorRequest;
import com.baseagent.selector.dto.SelectorResponse;
import com.baseagent.service.SystemRegistryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.MockitoAnnotations;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * RuleBasedSystemSelector 单元测试
 */
class RuleBasedSystemSelectorTest {

    @Mock
    private SystemRegistryService systemRegistry;

    @InjectMocks
    private RuleBasedSystemSelector selector;

    private SystemManifest createSystem(String id, String name, String riskLevel, List<String> keywords) {
        return SystemManifest.builder()
                .id(id)
                .name(name)
                .riskLevel(riskLevel)
                .keywords(keywords)
                .description("Test system: " + name)
                .build();
    }

    @BeforeEach
    void setUp() {
        MockitoAnnotations.openMocks(this);
    }

    @Nested
    @DisplayName("基本功能测试")
    class BasicFunctionTests {

        @Test
        @DisplayName("应返回默认优先级 100")
        void shouldReturnDefaultPriority() {
            assertEquals(100, selector.getPriority());
        }

        @Test
        @DisplayName("不支持语义匹配")
        void shouldNotSupportSemantic() {
            assertFalse(selector.supportsSemantic());
        }
    }

    @Nested
    @DisplayName("预过滤测试")
    class PreFilterTests {

        @Test
        @DisplayName("无过滤条件应返回所有系统")
        void shouldReturnAllSystemsWithoutFilter() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("kw1")),
                    createSystem("sys2", "System 2", "high", Arrays.asList("kw2"))
            );
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            List<SystemManifest> result = selector.preFilter(systems, request);

            assertEquals(2, result.size());
        }

        @Test
        @DisplayName("按系统 ID 过滤应正确工作")
        void shouldFilterBySystemIds() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("kw1")),
                    createSystem("sys2", "System 2", "high", Arrays.asList("kw2"))
            );
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .systemIds(Collections.singletonList("sys1"))
                    .build();

            List<SystemManifest> result = selector.preFilter(systems, request);

            assertEquals(1, result.size());
            assertEquals("sys1", result.get(0).getId());
        }

        @Test
        @DisplayName("按风险等级过滤应正确工作")
        void shouldFilterByRiskLevel() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("kw1")),
                    createSystem("sys2", "System 2", "high", Arrays.asList("kw2")),
                    createSystem("sys3", "System 3", "low", Arrays.asList("kw3"))
            );
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .riskLevel("low")
                    .build();

            List<SystemManifest> result = selector.preFilter(systems, request);

            assertEquals(2, result.size());
            assertTrue(result.stream().allMatch(s -> "low".equals(s.getRiskLevel())));
        }

        @Test
        @DisplayName("组合过滤应正确工作")
        void shouldCombineFilters() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("kw1")),
                    createSystem("sys2", "System 2", "high", Arrays.asList("kw2")),
                    createSystem("sys3", "System 3", "low", Arrays.asList("kw3"))
            );
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .systemIds(Arrays.asList("sys1", "sys3"))
                    .riskLevel("low")
                    .build();

            List<SystemManifest> result = selector.preFilter(systems, request);

            assertEquals(2, result.size());
            assertTrue(result.stream().allMatch(s -> "low".equals(s.getRiskLevel())));
        }
    }

    @Nested
    @DisplayName("选择逻辑测试")
    class SelectionLogicTests {

        @Test
        @DisplayName("空系统列表应返回错误")
        void shouldReturnErrorWhenNoSystems() {
            when(systemRegistry.getAllSystems()).thenReturn(Collections.emptyList());

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertFalse(response.isSuccessful());
            assertTrue(response.getErrorMessage().contains("No matching systems"));
        }

        @Test
        @DisplayName("只有一个系统时应直接返回")
        void shouldReturnSingleSystemDirectly() {
            SystemManifest singleSystem = createSystem("sys1", "System 1", "low", Arrays.asList("kw1"));
            when(systemRegistry.getAllSystems()).thenReturn(Collections.singletonList(singleSystem));

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertTrue(response.isSuccessful());
            assertEquals(singleSystem, response.getSelectedSystem());
            assertEquals(1.0, response.getConfidence());
            assertEquals(SelectorResponse.SelectionMethod.RULE_BASED, response.getMethod());
        }

        @Test
        @DisplayName("关键词匹配应返回正确结果")
        void shouldMatchByKeyword() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("python", "script")),
                    createSystem("sys2", "System 2", "low", Arrays.asList("java", "api")),
                    createSystem("sys3", "System 3", "low", Arrays.asList("web", "http"))
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("run a python script")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertTrue(response.isSuccessful());
            assertEquals("sys1", response.getSelectedSystem().getId());
            assertEquals(SelectorResponse.SelectionMethod.RULE_BASED, response.getMethod());
        }

        @Test
        @DisplayName("多关键词匹配应返回最佳匹配")
        void shouldReturnBestMatchWithMultipleKeywords() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("python")),
                    createSystem("sys2", "System 2", "low", Arrays.asList("python", "script", "automation"))
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("run python script automation")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertTrue(response.isSuccessful());
            assertEquals("sys2", response.getSelectedSystem().getId());
        }

        @Test
        @DisplayName("无关键词匹配应返回默认回退")
        void shouldReturnFallbackWhenNoKeywordMatch() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("python", "script")),
                    createSystem("sys2", "System 2", "low", Arrays.asList("java", "api"))
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("unknown command xyz")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertNotNull(response.getSelectedSystem());
            assertEquals(SelectorResponse.SelectionMethod.DEFAULT_FALLBACK, response.getMethod());
        }

        @Test
        @DisplayName("系统无关键词应作为回退")
        void shouldUseSystemWithoutKeywordsAsFallback() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", null),
                    createSystem("sys2", "System 2", "low", Collections.emptyList())
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("unknown")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertNotNull(response.getSelectedSystem());
            assertEquals(SelectorResponse.SelectionMethod.DEFAULT_FALLBACK, response.getMethod());
        }

        @Test
        @DisplayName("异常处理应返回错误响应")
        void shouldHandleExceptionAndReturnError() {
            when(systemRegistry.getAllSystems()).thenThrow(new RuntimeException("Database error"));

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNotNull(response);
            assertFalse(response.isSuccessful());
            assertTrue(response.getErrorMessage().contains("failed"));
        }
    }

    @Nested
    @DisplayName("置信度计算测试")
    class ConfidenceCalculationTests {

        @Test
        @DisplayName("单关键词匹配置信度应为 0.7")
        void shouldReturnCorrectConfidenceForSingleMatch() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("python")),
                    createSystem("sys2", "System 2", "low", Arrays.asList("java", "api"))
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("python script")
                    .build();

            SelectorResponse response = selector.select(request);

            assertEquals(0.7, response.getConfidence());
        }

        @Test
        @DisplayName("多关键词匹配应返回正确的置信度")
        void shouldReturnCorrectConfidenceForMultipleMatches() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("python", "script"))
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("python script")
                    .build();

            SelectorResponse response = selector.select(request);

            assertEquals(1.0, response.getConfidence());
        }

        @Test
        @DisplayName("多系统无关键词匹配应返回默认回退")
        void shouldReturnDefaultFallbackForMultipleSystemsWithEmptyKeywords() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Collections.emptyList()),
                    createSystem("sys2", "System 2", "low", Collections.emptyList())
            );
            when(systemRegistry.getAllSystems()).thenReturn(systems);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            // 多系统无关键词匹配时返回默认回退，置信度为0.0
            assertEquals(SelectorResponse.SelectionMethod.DEFAULT_FALLBACK, response.getMethod());
            assertEquals(0.0, response.getConfidence());
        }
    }
}
