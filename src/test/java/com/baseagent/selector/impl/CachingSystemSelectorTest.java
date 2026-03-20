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
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * CachingSystemSelector 单元测试
 */
class CachingSystemSelectorTest {

    @Mock
    private SystemSelector delegateSelector;

    private CachingSystemSelector cachingSelector;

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
        cachingSelector = new CachingSystemSelector(delegateSelector);
        ReflectionTestUtils.setField(cachingSelector, "cacheTtlMinutes", 5);
    }

    @Nested
    @DisplayName("缓存功能测试")
    class CacheFunctionTests {

        @Test
        @DisplayName("首次请求应调用委托选择器")
        void shouldCallDelegateOnFirstRequest() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse mockResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(mockResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test input")
                    .build();

            SelectorResponse response = cachingSelector.select(request);

            assertNotNull(response);
            verify(delegateSelector, times(1)).select(any(SelectorRequest.class));
        }

        @Test
        @DisplayName("相同请求第二次应命中缓存")
        void shouldHitCacheOnSecondRequest() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse mockResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(mockResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test input")
                    .build();

            // 第一次请求
            cachingSelector.select(request);
            // 第二次请求
            cachingSelector.select(request);

            // 应该只调用一次委托
            verify(delegateSelector, times(1)).select(any(SelectorRequest.class));
        }

        @Test
        @DisplayName("不同请求应分别调用委托")
        void shouldCallDelegateForDifferentRequests() {
            SystemManifest system1 = createSystem("sys1", "System 1");
            SystemManifest system2 = createSystem("sys2", "System 2");
            SelectorResponse mockResponse1 = SelectorResponse.success(system1, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            SelectorResponse mockResponse2 = SelectorResponse.success(system2, 0.8, SelectorResponse.SelectionMethod.RULE_BASED);

            when(delegateSelector.select(any(SelectorRequest.class)))
                    .thenReturn(mockResponse1)
                    .thenReturn(mockResponse2);

            SelectorRequest request1 = SelectorRequest.builder().userInput("input 1").build();
            SelectorRequest request2 = SelectorRequest.builder().userInput("input 2").build();

            cachingSelector.select(request1);
            cachingSelector.select(request2);

            verify(delegateSelector, times(2)).select(any(SelectorRequest.class));
        }

        @Test
        @DisplayName("委托返回 null 时不应缓存")
        void shouldNotCacheNullResponse() {
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(null);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test input")
                    .build();

            cachingSelector.select(request);
            cachingSelector.select(request);

            // 两次都应该调用委托，因为 null 不被缓存
            verify(delegateSelector, times(2)).select(any(SelectorRequest.class));
        }
    }

    @Nested
    @DisplayName("缓存管理测试")
    class CacheManagementTests {

        @Test
        @DisplayName("clearCache 应清空缓存")
        void shouldClearCache() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse mockResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(mockResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test input")
                    .build();

            // 填充缓存
            cachingSelector.select(request);
            assertEquals(1, cachingSelector.getCacheSize());

            // 清空缓存
            cachingSelector.clearCache();
            assertEquals(0, cachingSelector.getCacheSize());
        }

        @Test
        @DisplayName("getCacheSize 应返回缓存大小")
        void shouldReturnCacheSize() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse mockResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(mockResponse);

            SelectorRequest request1 = SelectorRequest.builder().userInput("input 1").build();
            SelectorRequest request2 = SelectorRequest.builder().userInput("input 2").build();

            cachingSelector.select(request1);
            cachingSelector.select(request2);

            assertEquals(2, cachingSelector.getCacheSize());
        }

        @Test
        @DisplayName("evictExpired 应移除过期条目")
        void shouldEvictExpiredEntries() {
            // 设置负的 TTL 使条目立即过期
            ReflectionTestUtils.setField(cachingSelector, "cacheTtlMinutes", -1);

            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse mockResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(mockResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test input")
                    .build();

            cachingSelector.select(request);
            assertEquals(1, cachingSelector.getCacheSize());

            // 驱逐过期条目
            cachingSelector.evictExpired();
            assertEquals(0, cachingSelector.getCacheSize());
        }
    }

    @Nested
    @DisplayName("委托方法测试")
    class DelegateMethodTests {

        @Test
        @DisplayName("preFilter 应委托给被包装的选择器")
        void shouldDelegatePreFilter() {
            List<SystemManifest> systems = Collections.singletonList(createSystem("sys1", "System 1"));
            SelectorRequest request = SelectorRequest.builder().userInput("test").build();

            when(delegateSelector.preFilter(anyList(), any(SelectorRequest.class))).thenReturn(systems);

            List<SystemManifest> result = cachingSelector.preFilter(systems, request);

            assertEquals(1, result.size());
            verify(delegateSelector, times(1)).preFilter(anyList(), any(SelectorRequest.class));
        }

        @Test
        @DisplayName("supportsSemantic 应委托给被包装的选择器")
        void shouldDelegateSupportsSemantic() {
            when(delegateSelector.supportsSemantic()).thenReturn(true);

            assertTrue(cachingSelector.supportsSemantic());
            verify(delegateSelector, times(1)).supportsSemantic();
        }

        @Test
        @DisplayName("getPriority 应委托给被包装的选择器")
        void shouldDelegateGetPriority() {
            when(delegateSelector.getPriority()).thenReturn(50);

            assertEquals(50, cachingSelector.getPriority());
            verify(delegateSelector, times(1)).getPriority();
        }
    }

    @Nested
    @DisplayName("缓存键生成测试")
    class CacheKeyGenerationTests {

        @Test
        @DisplayName("相同输入应生成相同缓存键")
        void shouldGenerateSameKeyForSameInput() {
            SystemManifest system = createSystem("sys1", "System 1");
            SelectorResponse mockResponse = SelectorResponse.success(system, 0.9, SelectorResponse.SelectionMethod.RULE_BASED);
            when(delegateSelector.select(any(SelectorRequest.class))).thenReturn(mockResponse);

            SelectorRequest request = SelectorRequest.builder()
                    .userInput("test input")
                    .build();

            // 多次请求相同输入
            for (int i = 0; i < 3; i++) {
                cachingSelector.select(request);
            }

            // 只调用一次委托
            verify(delegateSelector, times(1)).select(any(SelectorRequest.class));
        }
    }
}
