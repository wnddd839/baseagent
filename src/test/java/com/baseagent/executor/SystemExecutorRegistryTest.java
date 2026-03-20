package com.baseagent.executor;

import com.baseagent.model.SystemManifest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * SystemExecutorRegistry 单元测试
 */
class SystemExecutorRegistryTest {

    private SystemExecutorRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SystemExecutorRegistry();
    }

    @Test
    void shouldRegisterExecutor() {
        // given
        SystemExecutor executor = createMockExecutor("test-system", 100);

        // when
        registry.register(executor);

        // then
        assertTrue(registry.hasExecutor("test-system"));
        assertEquals(1, registry.getExecutors("test-system").size());
    }

    @Test
    void shouldReturnEmptyListForUnknownSystem() {
        // when
        List<SystemExecutor> executors = registry.getExecutors("unknown");

        // then
        assertNotNull(executors);
        assertTrue(executors.isEmpty());
    }

    @Test
    void shouldReturnBestExecutor() {
        // given
        SystemExecutor executor1 = createMockExecutor("test-system", 100);
        SystemExecutor executor2 = createMockExecutor("test-system", 50);
        registry.register(executor1);
        registry.register(executor2);

        // when
        SystemExecutor best = registry.getBestExecutor("test-system");

        // then
        assertNotNull(best);
        assertEquals(50, best.getPriority());
    }

    @Test
    void shouldSortByPriority() {
        // given
        SystemExecutor executor1 = createMockExecutor("test-system", 100);
        SystemExecutor executor2 = createMockExecutor("test-system", 50);
        SystemExecutor executor3 = createMockExecutor("test-system", 200);

        registry.register(executor1);
        registry.register(executor2);
        registry.register(executor3);

        // when
        List<SystemExecutor> executors = registry.getExecutors("test-system");

        // then
        assertEquals(3, executors.size());
        assertEquals(50, executors.get(0).getPriority());
        assertEquals(100, executors.get(1).getPriority());
        assertEquals(200, executors.get(2).getPriority());
    }

    @Test
    void shouldUnregisterExecutor() {
        // given
        SystemExecutor executor = createMockExecutor("test-system", 100);
        registry.register(executor);

        // when
        registry.unregister(executor);

        // then
        assertFalse(registry.hasExecutor("test-system"));
    }

    @Test
    void shouldGetSupportedSystems() {
        // given
        registry.register(createMockExecutor("system-a", 100));
        registry.register(createMockExecutor("system-b", 100));

        // when
        var systems = registry.getSupportedSystems();

        // then
        assertEquals(2, systems.size());
        assertTrue(systems.contains("system-a"));
        assertTrue(systems.contains("system-b"));
    }

    @Test
    void shouldThrowExceptionForNullExecutor() {
        // when/then
        assertThrows(IllegalArgumentException.class, () -> registry.register(null));
    }

    @Test
    void shouldThrowExceptionForNullManifest() {
        // given
        SystemExecutor executor = new SystemExecutor() {
            @Override
            public com.baseagent.model.SystemExecutionResult execute(com.baseagent.model.SystemExecutionContext context) {
                return null;
            }

            @Override
            public SystemManifest getManifest() {
                return null;
            }

            @Override
            public boolean supports(String systemId) {
                return false;
            }
        };

        // when/then
        assertThrows(IllegalArgumentException.class, () -> registry.register(executor));
    }

    @Test
    void shouldHandleNullSystemId() {
        // when
        assertFalse(registry.hasExecutor(null));
        assertNull(registry.getBestExecutor(null));

        List<SystemExecutor> executors = registry.getExecutors(null);
        assertNotNull(executors);
        assertTrue(executors.isEmpty());
    }

    private SystemExecutor createMockExecutor(String systemId, int priority) {
        return new SystemExecutor() {
            @Override
            public com.baseagent.model.SystemExecutionResult execute(com.baseagent.model.SystemExecutionContext context) {
                return com.baseagent.model.SystemExecutionResult.success(systemId, java.util.Collections.emptyMap(), 0L);
            }

            @Override
            public SystemManifest getManifest() {
                return SystemManifest.builder()
                        .id(systemId)
                        .name("Mock System")
                        .build();
            }

            @Override
            public boolean supports(String systemId) {
                return systemId != null && systemId.equals(this.getManifest().getId());
            }

            @Override
            public int getPriority() {
                return priority;
            }
        };
    }

    // ==================== 边界条件测试 ====================

    @Test
    void shouldReturnListWithSameExecutor() {
        // given
        SystemExecutor executor = createMockExecutor("test-system", 100);
        registry.register(executor);

        // when
        List<SystemExecutor> executors1 = registry.getExecutors("test-system");
        List<SystemExecutor> executors2 = registry.getExecutors("test-system");

        // then - both lists should contain the same executor
        assertEquals(1, executors1.size());
        assertEquals(1, executors2.size());
        assertSame(executors1.get(0), executors2.get(0));
    }

    @Test
    void shouldReturnUnmodifiableSupportedSystems() {
        // given
        registry.register(createMockExecutor("system-a", 100));

        // when
        var systems = registry.getSupportedSystems();

        // then - should be unmodifiable
        assertThrows(UnsupportedOperationException.class, () -> systems.add("new-system"));
    }

    @Test
    void shouldReturnUnmodifiableAllExecutors() {
        // given
        SystemExecutor executor = createMockExecutor("test-system", 100);
        registry.register(executor);

        // when
        List<SystemExecutor> allExecutors = registry.getAllExecutors();

        // then - should be unmodifiable
        assertThrows(UnsupportedOperationException.class, () -> allExecutors.add(executor));
    }

    @Test
    void shouldReturnEmptyListForUnknownSystemId() {
        // when
        List<SystemExecutor> executors = registry.getExecutors("unknown-system");

        // then
        assertNotNull(executors);
        assertTrue(executors.isEmpty());
    }

    @Test
    void shouldReturnNullBestExecutorForUnknownSystem() {
        // when
        SystemExecutor best = registry.getBestExecutor("unknown-system");

        // then
        assertNull(best);
    }

    @Test
    void shouldReturnEmptySupportedSystems() {
        // when
        var systems = registry.getSupportedSystems();

        // then
        assertNotNull(systems);
        assertTrue(systems.isEmpty());
    }

    @Test
    void shouldUnregisterExecutorFromAllLists() {
        // given
        SystemExecutor executor = createMockExecutor("test-system", 100);
        registry.register(executor);
        assertTrue(registry.hasExecutor("test-system"));

        // when
        registry.unregister(executor);

        // then
        assertFalse(registry.hasExecutor("test-system"));
        assertFalse(registry.getAllExecutors().contains(executor));
    }

    @Test
    void shouldHandleUnregisterNullExecutor() {
        // when/then - should not throw
        assertDoesNotThrow(() -> registry.unregister(null));
    }

    @Test
    void shouldHandleUnregisterExecutorWithNullManifest() {
        // given
        SystemExecutor executor = new SystemExecutor() {
            @Override
            public com.baseagent.model.SystemExecutionResult execute(com.baseagent.model.SystemExecutionContext context) {
                return null;
            }

            @Override
            public SystemManifest getManifest() {
                return null;
            }

            @Override
            public boolean supports(String systemId) {
                return false;
            }
        };

        // when/then - should not throw
        assertDoesNotThrow(() -> registry.unregister(executor));
    }

    @Test
    void shouldHandleUnregisterExecutorWithNullSystemId() {
        // given
        SystemExecutor executor = new SystemExecutor() {
            @Override
            public com.baseagent.model.SystemExecutionResult execute(com.baseagent.model.SystemExecutionContext context) {
                return null;
            }

            @Override
            public SystemManifest getManifest() {
                return SystemManifest.builder()
                        .id(null)
                        .name("Mock")
                        .build();
            }

            @Override
            public boolean supports(String systemId) {
                return false;
            }
        };

        // when/then - should not throw
        assertDoesNotThrow(() -> registry.unregister(executor));
    }

    @Test
    void shouldRemoveSystemFromMapWhenLastExecutorUnregistered() {
        // given
        SystemExecutor executor1 = createMockExecutor("test-system", 100);
        SystemExecutor executor2 = createMockExecutor("test-system", 50);
        registry.register(executor1);
        registry.register(executor2);
        assertTrue(registry.hasExecutor("test-system"));

        // when
        registry.unregister(executor1);
        assertTrue(registry.hasExecutor("test-system")); // still has executor2

        registry.unregister(executor2);
        assertFalse(registry.hasExecutor("test-system")); // no more executors

        // then - system should be removed from supported systems
        assertFalse(registry.getSupportedSystems().contains("test-system"));
    }

    @Test
    void shouldRegisterMultipleExecutorsForSameSystem() {
        // given
        SystemExecutor executor1 = createMockExecutor("test-system", 100);
        SystemExecutor executor2 = createMockExecutor("test-system", 50);

        // when
        registry.register(executor1);
        registry.register(executor2);

        // then
        assertEquals(2, registry.getExecutors("test-system").size());
        assertEquals(2, registry.getAllExecutors().size());
    }

    @Test
    void shouldReturnAllExecutors() {
        // given
        registry.register(createMockExecutor("system-a", 100));
        registry.register(createMockExecutor("system-b", 100));
        registry.register(createMockExecutor("system-c", 100));

        // when
        List<SystemExecutor> allExecutors = registry.getAllExecutors();

        // then
        assertEquals(3, allExecutors.size());
    }

    @Test
    void shouldSortExecutorsByPriorityAscending() {
        // given
        registry.register(createMockExecutor("test-system", 200));
        registry.register(createMockExecutor("test-system", 50));
        registry.register(createMockExecutor("test-system", 150));

        // when
        List<SystemExecutor> executors = registry.getExecutors("test-system");

        // then - should be sorted by priority (ascending)
        assertEquals(50, executors.get(0).getPriority());
        assertEquals(150, executors.get(1).getPriority());
        assertEquals(200, executors.get(2).getPriority());
    }

    @Test
    void shouldReturnBestExecutorWithLowestPriority() {
        // given
        registry.register(createMockExecutor("test-system", 100));
        registry.register(createMockExecutor("test-system", 10)); // lowest priority
        registry.register(createMockExecutor("test-system", 50));

        // when
        SystemExecutor best = registry.getBestExecutor("test-system");

        // then
        assertEquals(10, best.getPriority());
    }

    @Test
    void shouldThrowExceptionForNullManifestId() {
        // given
        SystemExecutor executor = new SystemExecutor() {
            @Override
            public com.baseagent.model.SystemExecutionResult execute(com.baseagent.model.SystemExecutionContext context) {
                return null;
            }

            @Override
            public SystemManifest getManifest() {
                return SystemManifest.builder()
                        .id(null) // null id
                        .name("Mock")
                        .build();
            }

            @Override
            public boolean supports(String systemId) {
                return false;
            }
        };

        // when/then
        assertThrows(IllegalArgumentException.class, () -> registry.register(executor));
    }
}
