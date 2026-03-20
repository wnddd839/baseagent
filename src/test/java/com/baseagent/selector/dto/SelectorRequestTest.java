package com.baseagent.selector.dto;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SelectorRequest 单元测试
 */
class SelectorRequestTest {

    @Nested
    @DisplayName("构造函数测试")
    class ConstructorTests {

        @Test
        @DisplayName("无参构造函数应创建默认值对象")
        void shouldCreateWithDefaultValues() {
            SelectorRequest request = new SelectorRequest();

            assertNull(request.getUserInput());
            assertNull(request.getSystemIds());
            assertNull(request.getRiskLevel());
            assertNull(request.getContext());
            assertTrue(request.isSemanticEnabled());
            assertEquals(3, request.getMaxCandidates());
        }

        @Test
        @DisplayName("全参构造函数应正确设置所有属性")
        void shouldCreateWithAllParameters() {
            List<String> systemIds = Arrays.asList("system1", "system2");
            SelectorRequest request = new SelectorRequest(
                    "test input",
                    systemIds,
                    "low",
                    "test context",
                    false,
                    5
            );

            assertEquals("test input", request.getUserInput());
            assertEquals(systemIds, request.getSystemIds());
            assertEquals("low", request.getRiskLevel());
            assertEquals("test context", request.getContext());
            assertFalse(request.isSemanticEnabled());
            assertEquals(5, request.getMaxCandidates());
        }
    }

    @Nested
    @DisplayName("Builder 测试")
    class BuilderTests {

        @Test
        @DisplayName("Builder 应正确设置所有属性")
        void shouldBuildWithAllProperties() {
            List<String> systemIds = Arrays.asList("system1", "system2");
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("build test")
                    .systemIds(systemIds)
                    .riskLevel("high")
                    .context("build context")
                    .semanticEnabled(false)
                    .maxCandidates(10)
                    .build();

            assertEquals("build test", request.getUserInput());
            assertEquals(systemIds, request.getSystemIds());
            assertEquals("high", request.getRiskLevel());
            assertEquals("build context", request.getContext());
            assertFalse(request.isSemanticEnabled());
            assertEquals(10, request.getMaxCandidates());
        }

        @Test
        @DisplayName("Builder 默认值测试")
        void shouldHaveDefaultValues() {
            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test")
                    .build();

            assertEquals("test", request.getUserInput());
            assertTrue(request.isSemanticEnabled());
            assertEquals(3, request.getMaxCandidates());
        }
    }
}
