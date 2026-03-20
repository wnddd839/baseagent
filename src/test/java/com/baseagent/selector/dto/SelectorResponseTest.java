package com.baseagent.selector.dto;

import com.baseagent.model.SystemManifest;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SelectorResponse 单元测试
 */
class SelectorResponseTest {

    private SystemManifest createSystemManifest(String id, String name, List<String> keywords) {
        return SystemManifest.builder()
                .id(id)
                .name(name)
                .keywords(keywords)
                .description("Test system")
                .build();
    }

    @Nested
    @DisplayName("构造函数测试")
    class ConstructorTests {

        @Test
        @DisplayName("无参构造函数应创建默认值对象")
        void shouldCreateWithDefaultValues() {
            SelectorResponse response = new SelectorResponse();

            assertNull(response.getSelectedSystem());
            assertNotNull(response.getCandidates());
            assertTrue(response.getCandidates().isEmpty());
            assertEquals(0.0, response.getConfidence());
            assertEquals(SelectorResponse.SelectionMethod.RULE_BASED, response.getMethod());
            assertFalse(response.isFallbackUsed());
            assertNull(response.getErrorMessage());
        }
    }

    @Nested
    @DisplayName("success 工厂方法测试")
    class SuccessFactoryTests {

        @Test
        @DisplayName("success 应创建成功的响应")
        void shouldCreateSuccessResponse() {
            SystemManifest system = createSystemManifest("sys1", "System 1", Arrays.asList("keyword1"));
            SelectorResponse response = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.LLM_SEMANTIC);

            assertNotNull(response);
            assertEquals(system, response.getSelectedSystem());
            assertEquals(0.9, response.getConfidence());
            assertEquals(SelectorResponse.SelectionMethod.LLM_SEMANTIC, response.getMethod());
            assertFalse(response.isFallbackUsed());
            assertNull(response.getErrorMessage());
        }

        @Test
        @DisplayName("success 应支持不同的选择方法")
        void shouldSupportDifferentSelectionMethods() {
            SystemManifest system = createSystemManifest("sys1", "System 1", null);

            SelectorResponse llmResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.LLM_SEMANTIC);
            SelectorResponse ruleResponse = SelectorResponse.success(system, 0.7, SelectorResponse.SelectionMethod.RULE_BASED);

            assertEquals(SelectorResponse.SelectionMethod.LLM_SEMANTIC, llmResponse.getMethod());
            assertEquals(SelectorResponse.SelectionMethod.RULE_BASED, ruleResponse.getMethod());
        }
    }

    @Nested
    @DisplayName("fallback 工厂方法测试")
    class FallbackFactoryTests {

        @Test
        @DisplayName("fallback 应创建回退响应")
        void shouldCreateFallbackResponse() {
            SystemManifest system = createSystemManifest("sys1", "System 1", null);
            SelectorResponse response = SelectorResponse.fallback(system, 0.5, SelectorResponse.SelectionMethod.DEFAULT_FALLBACK);

            assertNotNull(response);
            assertEquals(system, response.getSelectedSystem());
            assertEquals(0.5, response.getConfidence());
            assertTrue(response.isFallbackUsed());
            assertEquals(SelectorResponse.SelectionMethod.DEFAULT_FALLBACK, response.getMethod());
        }
    }

    @Nested
    @DisplayName("candidates 工厂方法测试")
    class CandidatesFactoryTests {

        @Test
        @DisplayName("candidates 应创建候选响应")
        void shouldCreateCandidatesResponse() {
            List<SystemManifest> candidates = Arrays.asList(
                    createSystemManifest("sys1", "System 1", Arrays.asList("kw1")),
                    createSystemManifest("sys2", "System 2", Arrays.asList("kw2"))
            );

            SelectorResponse response = SelectorResponse.candidates(candidates, 0.6, SelectorResponse.SelectionMethod.LLM_SEMANTIC);

            assertNotNull(response);
            assertNull(response.getSelectedSystem());
            assertEquals(2, response.getCandidates().size());
            assertEquals(0.6, response.getConfidence());
            assertEquals(SelectorResponse.SelectionMethod.LLM_SEMANTIC, response.getMethod());
        }

        @Test
        @DisplayName("candidates 应支持空列表")
        void shouldSupportEmptyCandidatesList() {
            SelectorResponse response = SelectorResponse.candidates(Collections.emptyList(), 0.0, SelectorResponse.SelectionMethod.RULE_BASED);

            assertNotNull(response);
            assertTrue(response.getCandidates().isEmpty());
        }
    }

    @Nested
    @DisplayName("error 工厂方法测试")
    class ErrorFactoryTests {

        @Test
        @DisplayName("error 应创建错误响应")
        void shouldCreateErrorResponse() {
            SelectorResponse response = SelectorResponse.error("No matching systems found");

            assertNotNull(response);
            assertNull(response.getSelectedSystem());
            assertTrue(response.getCandidates().isEmpty());
            assertEquals("No matching systems found", response.getErrorMessage());
            assertEquals(SelectorResponse.SelectionMethod.DEFAULT_FALLBACK, response.getMethod());
        }

        @Test
        @DisplayName("error 应支持不同错误消息")
        void shouldSupportDifferentErrorMessages() {
            SelectorResponse response1 = SelectorResponse.error("Error 1");
            SelectorResponse response2 = SelectorResponse.error("Error 2");

            assertEquals("Error 1", response1.getErrorMessage());
            assertEquals("Error 2", response2.getErrorMessage());
        }
    }

    @Nested
    @DisplayName("辅助方法测试")
    class HelperMethodTests {

        @Test
        @DisplayName("isSuccessful 应正确判断成功响应")
        void shouldCheckSuccessCorrectly() {
            SystemManifest system = createSystemManifest("sys1", "System 1", null);

            SelectorResponse successResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.LLM_SEMANTIC);
            assertTrue(successResponse.isSuccessful());

            SelectorResponse errorResponse = SelectorResponse.error("Error");
            assertFalse(errorResponse.isSuccessful());
        }

        @Test
        @DisplayName("isSuccessful 应在 selectedSystem 为 null 时返回 false")
        void shouldReturnFalseWhenSelectedSystemIsNull() {
            List<SystemManifest> candidates = Arrays.asList(
                    createSystemManifest("sys1", "System 1", null)
            );
            SelectorResponse response = SelectorResponse.candidates(candidates, 0.5, SelectorResponse.SelectionMethod.LLM_SEMANTIC);
            assertFalse(response.isSuccessful());
        }

        @Test
        @DisplayName("isHighConfidence 应正确判断置信度")
        void shouldCheckHighConfidenceCorrectly() {
            SystemManifest system = createSystemManifest("sys1", "System 1", null);

            SelectorResponse highConfResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.LLM_SEMANTIC);
            assertTrue(highConfResponse.isHighConfidence(0.8));
            assertFalse(highConfResponse.isHighConfidence(0.95));

            SelectorResponse lowConfResponse = SelectorResponse.success(system, 0.5, SelectorResponse.SelectionMethod.RULE_BASED);
            assertFalse(lowConfResponse.isHighConfidence(0.8));
        }

        @Test
        @DisplayName("isHighConfidence 应处理 null 置信度")
        void shouldHandleNullConfidence() {
            SelectorResponse response = new SelectorResponse();
            // confidence 默认是 0.0
            assertFalse(response.isHighConfidence(0.8));
        }
    }
}
