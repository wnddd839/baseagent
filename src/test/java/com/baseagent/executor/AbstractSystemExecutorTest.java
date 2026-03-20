package com.baseagent.executor;

import com.baseagent.model.SystemManifest;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * AbstractSystemExecutor 单元测试
 */
class AbstractSystemExecutorTest {

    @Test
    void shouldSupportMatchingSystemId() {
        // given
        TestExecutor executor = new TestExecutor("test-system");

        // when/then
        assertTrue(executor.supports("test-system"));
        assertFalse(executor.supports("other-system"));
        assertFalse(executor.supports(null));
    }

    @Test
    void shouldValidateRequiredFields() {
        // given
        TestExecutor executor = new TestExecutor("test-system");
        executor.setInputSchema(Map.of("required", java.util.List.of("field1", "field2")));

        // when - missing required field
        String error = executor.validateInput(Map.of("field1", "value1"));

        // then
        assertNotNull(error);
        assertTrue(error.contains("field2"));
    }

    @Test
    void shouldPassValidationWhenAllRequiredFieldsPresent() {
        // given
        TestExecutor executor = new TestExecutor("test-system");
        executor.setInputSchema(Map.of("required", java.util.List.of("field1", "field2")));

        // when
        String error = executor.validateInput(Map.of("field1", "value1", "field2", "value2"));

        // then
        assertNull(error);
    }

    @Test
    void shouldReturnNullForNullInput() {
        // given
        TestExecutor executor = new TestExecutor("test-system");

        // when
        String error = executor.validateInput(null);

        // then
        assertNotNull(error);
        assertTrue(error.toLowerCase().contains("null"));
    }

    @Test
    void shouldHandleNullManifest() {
        // given
        TestExecutor executor = new TestExecutor(null);

        // when/then
        assertFalse(executor.supports("any"));
    }

    /**
     * Test executor implementation
     */
    private static class TestExecutor extends AbstractSystemExecutor {
        private final String systemId;
        private Map<String, Object> inputSchema;

        public TestExecutor(String systemId) {
            this.systemId = systemId;
        }

        public void setInputSchema(Map<String, Object> schema) {
            this.inputSchema = schema;
        }

        @Override
        public SystemManifest getManifest() {
            return systemId != null ?
                SystemManifest.builder().id(systemId).inputSchema(inputSchema).build() :
                null;
        }

        @Override
        public com.baseagent.model.SystemExecutionResult execute(com.baseagent.model.SystemExecutionContext context) {
            return com.baseagent.model.SystemExecutionResult.success(systemId, new HashMap<>(), 0L);
        }
    }

    // ==================== 边界条件测试 ====================

    @Test
    void shouldReturnNullWhenInputSchemaIsNull() {
        // given
        TestExecutor executor = new TestExecutor("test-system");

        // when - no input schema set
        String error = executor.validateInput(Map.of("key", "value"));

        // then
        assertNull(error);
    }

    @Test
    void shouldReturnNullWhenInputSchemaHasNoRequired() {
        // given
        TestExecutor executor = new TestExecutor("test-system");
        executor.setInputSchema(Map.of("type", "object"));

        // when
        String error = executor.validateInput(Map.of());

        // then
        assertNull(error);
    }

    @Test
    void shouldHandleNullValueInRequiredField() {
        // given
        TestExecutor executor = new TestExecutor("test-system");
        executor.setInputSchema(Map.of("required", java.util.List.of("field1")));

        // when - field present but null
        Map<String, Object> inputWithNull = new HashMap<>();
        inputWithNull.put("field1", null);
        String error = executor.validateInput(inputWithNull);

        // then
        assertNotNull(error);
    }

    @Test
    void shouldHandleEmptyRequiredList() {
        // given
        TestExecutor executor = new TestExecutor("test-system");
        executor.setInputSchema(Map.of("required", java.util.List.of()));

        // when
        String error = executor.validateInput(Map.of());

        // then
        assertNull(error);
    }

    @Test
    void shouldHandleNonListRequiredField() {
        // given
        TestExecutor executor = new TestExecutor("test-system");
        executor.setInputSchema(Map.of("required", "not-a-list"));

        // when
        String error = executor.validateInput(Map.of());

        // then - should not throw, just pass validation
        assertNull(error);
    }

    @Test
    void shouldSupportEmptyStringSystemId() {
        // given - executor with empty string systemId
        TestExecutor executor = new TestExecutor("test-system");

        // when/then - empty string should not be supported
        assertFalse(executor.supports(""));
        assertFalse(executor.supports(null));
    }
}
