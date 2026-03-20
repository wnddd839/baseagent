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
import org.springframework.test.util.ReflectionTestUtils;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * LLMSystemSelector 单元测试
 * 注意: 由于 LLMSystemSelector 依赖复杂的 Spring AI ChatClient，
 * 这里的测试主要覆盖非 LLM 调用路径和基本逻辑
 */
class LLMSystemSelectorTest {

    @Mock
    private SystemRegistryService systemRegistry;

    @InjectMocks
    private LLMSystemSelector selector;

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
        // 设置私有字段
        ReflectionTestUtils.setField(selector, "semanticEnabled", true);
        ReflectionTestUtils.setField(selector, "confidenceThreshold", 0.8);
        ReflectionTestUtils.setField(selector, "maxCandidates", 3);
    }

    @Nested
    @DisplayName("基本功能测试")
    class BasicFunctionTests {

        @Test
        @DisplayName("应返回优先级 10")
        void shouldReturnPriority10() {
            assertEquals(10, selector.getPriority());
        }

        @Test
        @DisplayName("支持语义匹配")
        void shouldSupportSemantic() {
            assertTrue(selector.supportsSemantic());
        }
    }

    @Nested
    @DisplayName("LLM 不可用时测试")
    class LlmUnavailableTests {

        @Test
        @DisplayName("ChatClient 为 null 时应返回 null")
        void shouldReturnNullWhenChatClientIsNull() {
            ReflectionTestUtils.setField(selector, "chatClient", null);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNull(response);
        }

        @Test
        @DisplayName("semanticEnabled 为 false 时应返回 null")
        void shouldReturnNullWhenSemanticDisabled() {
            ReflectionTestUtils.setField(selector, "semanticEnabled", false);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNull(response);
        }

        @Test
        @DisplayName("selectorSystemPrompt 为 null 时应返回 null")
        void shouldReturnNullWhenSystemPromptIsNull() {
            ReflectionTestUtils.setField(selector, "selectorSystemPrompt", null);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNull(response);
        }

        @Test
        @DisplayName("selectorUserPrompt 为 null 时应返回 null")
        void shouldReturnNullWhenUserPromptIsNull() {
            ReflectionTestUtils.setField(selector, "selectorUserPrompt", null);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNull(response);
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
                    createSystem("sys2", "System 2", "high", Arrays.asList("kw2"))
            );
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .riskLevel("high")
                    .build();

            List<SystemManifest> result = selector.preFilter(systems, request);

            assertEquals(1, result.size());
            assertEquals("high", result.get(0).getRiskLevel());
        }

        @Test
        @DisplayName("按不存在的风险等级过滤应返回空列表")
        void shouldReturnEmptyForNonExistentRiskLevel() {
            List<SystemManifest> systems = Arrays.asList(
                    createSystem("sys1", "System 1", "low", Arrays.asList("kw1"))
            );
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .riskLevel("critical")
                    .build();

            List<SystemManifest> result = selector.preFilter(systems, request);

            assertTrue(result.isEmpty());
        }
    }

    @Nested
    @DisplayName("异常场景测试")
    class ExceptionHandlingTests {

        @Test
        @DisplayName("系统注册服务异常应返回 null")
        void shouldReturnNullWhenRegistryThrowsException() {
            // 设置 LLM 可用
            ReflectionTestUtils.setField(selector, "semanticEnabled", false);

            when(systemRegistry.getAllSystems()).thenThrow(new RuntimeException("Database error"));

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            SelectorResponse response = selector.select(request);

            assertNull(response);
        }
    }
}
