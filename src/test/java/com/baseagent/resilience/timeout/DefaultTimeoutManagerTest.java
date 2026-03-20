package com.baseagent.resilience.timeout;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

/**
 * DefaultTimeoutManager 单元测试
 */
class DefaultTimeoutManagerTest {

    private DefaultTimeoutManager createTimeoutManager(String systemId) {
        return DefaultTimeoutManager.builder(systemId)
                .timeoutMs(5000L)
                .build();
    }

    @Nested
    @DisplayName("构造函数测试")
    class ConstructorTests {

        @Test
        @DisplayName("使用默认配置创建应使用默认超时时间")
        void shouldUseDefaultTimeoutWhenNotSpecified() {
            DefaultTimeoutManager manager = new DefaultTimeoutManager("test-system");

            assertEquals(DefaultTimeoutManager.DEFAULT_TIMEOUT_MS, manager.getTimeout());
            assertEquals("test-system", manager.getSystemId());
        }

        @Test
        @DisplayName("使用自定义超时时间创建应正确设置")
        void shouldUseCustomTimeoutWhenSpecified() {
            DefaultTimeoutManager manager = new DefaultTimeoutManager("test-system", 10000L);

            assertEquals(10000L, manager.getTimeout());
            assertEquals("test-system", manager.getSystemId());
        }

        @Test
        @DisplayName("Builder 应正确工作")
        void builderShouldWork() {
            DefaultTimeoutManager manager = DefaultTimeoutManager.builder("test-system")
                    .timeoutMs(8000L)
                    .build();

            assertEquals("test-system", manager.getSystemId());
            assertEquals(8000L, manager.getTimeout());
        }
    }

    @Nested
    @DisplayName("超时执行测试")
    class ExecuteWithTimeoutTests {

        @Test
        @DisplayName("任务应在超时时间内完成")
        void shouldCompleteWithinTimeout() throws Exception {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            String result = manager.executeWithTimeout(() -> {
                Thread.sleep(100);
                return "success";
            }, 5000L);

            assertEquals("success", result);
        }

        @Test
        @DisplayName("任务超时应抛出 TimeoutException")
        void shouldThrowTimeoutExceptionOnTimeout() {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            assertThrows(TimeoutException.class, () -> {
                manager.executeWithTimeout(() -> {
                    Thread.sleep(10000);
                    return "too late";
                }, 100L);
            });
        }

        @Test
        @DisplayName("任务执行异常应正确传播")
        void shouldPropagateTaskException() {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            assertThrows(RuntimeException.class, () -> {
                manager.executeWithTimeout(() -> {
                    throw new RuntimeException("Task failed");
                }, 5000L);
            });
        }

        @Test
        @DisplayName("指定超时时间应为 0 时使用默认超时")
        void shouldUseDefaultTimeoutWhenSpecifiedIsZero() throws Exception {
            DefaultTimeoutManager manager = DefaultTimeoutManager.builder("test-system")
                    .timeoutMs(10000L)
                    .build();

            String result = manager.executeWithTimeout(() -> {
                Thread.sleep(50);
                return "success";
            }, 0L);

            assertEquals("success", result);
        }
    }

    @Nested
    @DisplayName("超时设置测试")
    class TimeoutSettingTests {

        @Test
        @DisplayName("设置超时时间应正确更新")
        void shouldUpdateTimeout() {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            manager.setTimeout(15000L);

            assertEquals(15000L, manager.getTimeout());
        }

        @Test
        @DisplayName("设置超时时间为负数应抛出异常")
        void shouldThrowOnNegativeTimeout() {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            assertThrows(IllegalArgumentException.class, () -> {
                manager.setTimeout(-1000L);
            });
        }

        @Test
        @DisplayName("设置超时时间为零应抛出异常")
        void shouldThrowOnZeroTimeout() {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            assertThrows(IllegalArgumentException.class, () -> {
                manager.setTimeout(0L);
            });
        }
    }

    @Nested
    @DisplayName("关闭测试")
    class ShutdownTests {

        @Test
        @DisplayName("shutdown 应正确关闭执行器")
        void shouldShutdownExecutor() {
            DefaultTimeoutManager manager = createTimeoutManager("test-system");

            manager.shutdown();

            // 执行器已关闭，再次提交任务应失败
            assertThrows(RejectedExecutionException.class, () -> {
                manager.executeWithTimeout(() -> "test", 1000L);
            });
        }
    }

    @Nested
    @DisplayName("系统 ID 测试")
    class SystemIdTests {

        @Test
        @DisplayName("getSystemId 应返回正确的系统 ID")
        void shouldReturnCorrectSystemId() {
            DefaultTimeoutManager manager = new DefaultTimeoutManager("my-system", 5000L);

            assertEquals("my-system", manager.getSystemId());
        }

        @Test
        @DisplayName("不同的系统应有不同的系统 ID")
        void shouldHaveDifferentSystemIds() {
            DefaultTimeoutManager manager1 = DefaultTimeoutManager.builder("system-1").build();
            DefaultTimeoutManager manager2 = DefaultTimeoutManager.builder("system-2").build();

            assertEquals("system-1", manager1.getSystemId());
            assertEquals("system-2", manager2.getSystemId());
        }
    }
}
