package com.baseagent.service;

import com.baseagent.model.ExecutionEvent;
import com.baseagent.repository.ExecutionEventRepository;
import com.baseagent.util.TestDataFactory;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
@DisplayName("EventService Unit Tests")
class EventServiceTest {

    @InjectMocks
    private EventService eventService;

    @Mock
    private ExecutionEventRepository eventRepository;

    @Spy
    private ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        // Reset any common state if needed
    }

    // ==================== recordEvent tests ====================

    @Test
    @DisplayName("recordEvent should create event with default severity")
    void recordEvent_shouldCreateEvent_withDefaultSeverity() {
        // Given
        String runId = "run_001";
        String eventType = "TEST_EVENT";
        String eventData = "test data";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordEvent(runId, eventType, eventData);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getRunId()).isEqualTo(runId);
        assertThat(result.getEventType()).isEqualTo(eventType);
        assertThat(result.getEventData()).isEqualTo(eventData);
        assertThat(result.getSeverity()).isEqualTo(ExecutionEvent.SEVERITY_INFO);
    }

    @Test
    @DisplayName("recordEvent should create event with stepId")
    void recordEvent_shouldCreateEvent_withStepId() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String eventType = "TEST_EVENT";
        String eventData = "test data";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordEvent(runId, stepId, eventType, eventData);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getStepId()).isEqualTo(stepId);
    }

    @Test
    @DisplayName("recordEvent should create event with custom severity")
    void recordEvent_shouldCreateEvent_withCustomSeverity() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String eventType = "TEST_EVENT";
        String eventData = "test data";
        String severity = ExecutionEvent.SEVERITY_ERROR;

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordEvent(runId, stepId, eventType, eventData, severity);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getSeverity()).isEqualTo(severity);
    }

    // ==================== recordEventWithMap tests ====================

    @Test
    @DisplayName("recordEventWithMap should serialize map to JSON")
    void recordEventWithMap_shouldSerializeMap_toJson() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String eventType = "TEST_EVENT";
        Map<String, Object> data = new HashMap<>();
        data.put("key1", "value1");
        data.put("key2", 123);

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordEventWithMap(runId, stepId, eventType, data);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventData()).contains("key1", "value1");
    }

    @Test
    @DisplayName("recordEventWithMap should handle serialization error gracefully")
    void recordEventWithMap_shouldHandleSerializationError() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String eventType = "TEST_EVENT";
        // Create an object that cannot be serialized
        Object nonSerializable = new Object() {
            @Override
            public String toString() {
                throw new RuntimeException("Cannot serialize");
            }
        };
        Map<String, Object> data = new HashMap<>();
        data.put("bad", nonSerializable);

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordEventWithMap(runId, stepId, eventType, data);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getSeverity()).isEqualTo(ExecutionEvent.SEVERITY_ERROR);
    }

    // ==================== Convenience method tests ====================

    @Test
    @DisplayName("recordRunCreated should create RUN_CREATED event")
    void recordRunCreated_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String userInput = "test input";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunCreated(runId, userInput);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_CREATED);
        assertThat(result.getEventData()).contains("userInput");
    }

    @Test
    @DisplayName("recordRunStarted should create RUN_STARTED event")
    void recordRunStarted_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String systemId = "test-system";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunStarted(runId, systemId);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_STARTED);
    }

    @Test
    @DisplayName("recordRunCompleted should create RUN_COMPLETED event")
    void recordRunCompleted_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String outcome = "success";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunCompleted(runId, outcome);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_COMPLETED);
    }

    @Test
    @DisplayName("recordRunFailed should create RUN_FAILED event")
    void recordRunFailed_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String error = "Something went wrong";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunFailed(runId, error);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_FAILED);
    }

    @Test
    @DisplayName("recordPlanCreated should create PLAN_CREATED event")
    void recordPlanCreated_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String planId = "plan_001";
        int stepCount = 5;

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordPlanCreated(runId, planId, stepCount);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_PLAN_CREATED);
        assertThat(result.getEventData()).contains("planId", "stepCount");
    }

    @Test
    @DisplayName("recordStepStarted should create STEP_STARTED event")
    void recordStepStarted_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String systemId = "test-system";
        String action = "execute";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordStepStarted(runId, stepId, systemId, action);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_STEP_STARTED);
        assertThat(result.getStepId()).isEqualTo(stepId);
    }

    @Test
    @DisplayName("recordStepCompleted should create STEP_COMPLETED event")
    void recordStepCompleted_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        Map<String, Object> result = new HashMap<>();
        result.put("output", "success");

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent resultEvent = eventService.recordStepCompleted(runId, stepId, result);

        // Then
        assertThat(resultEvent).isNotNull();
        assertThat(resultEvent.getEventType()).isEqualTo(ExecutionEvent.EVENT_STEP_COMPLETED);
    }

    @Test
    @DisplayName("recordStepFailed should create STEP_FAILED event")
    void recordStepFailed_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String error = "Step failed";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordStepFailed(runId, stepId, error);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_STEP_FAILED);
    }

    @Test
    @DisplayName("recordStepAwaitingApproval should create STEP_AWAITING_APPROVAL event")
    void recordStepAwaitingApproval_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String approvalId = "approval_001";
        String reason = "Needs approval";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordStepAwaitingApproval(runId, stepId, approvalId, reason);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_STEP_AWAITING_APPROVAL);
    }

    @Test
    @DisplayName("recordRunApproved should create RUN_APPROVED event")
    void recordRunApproved_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String approvalId = "approval_001";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunApproved(runId, stepId, approvalId);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_APPROVED);
    }

    @Test
    @DisplayName("recordRunRejected should create RUN_REJECTED event")
    void recordRunRejected_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String approvalId = "approval_001";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunRejected(runId, stepId, approvalId);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_REJECTED);
    }

    @Test
    @DisplayName("recordRunResumed should create RUN_RESUMED event")
    void recordRunResumed_shouldCreateEvent() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        String reason = "Resuming after approval";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result = eventService.recordRunResumed(runId, stepId, reason);

        // Then
        assertThat(result).isNotNull();
        assertThat(result.getEventType()).isEqualTo(ExecutionEvent.EVENT_RUN_RESUMED);
    }

    // ==================== Query method tests ====================

    @Test
    @DisplayName("getEventsByRunId should return events for run")
    void getEventsByRunId_shouldReturnEvents() {
        // Given
        String runId = "run_001";
        List<ExecutionEvent> events = List.of(
                TestDataFactory.createExecutionEvent("evt_1", runId, "EVENT_1"),
                TestDataFactory.createExecutionEvent("evt_2", runId, "EVENT_2")
        );
        when(eventRepository.findByRunIdOrderByTimestampAsc(runId)).thenReturn(events);

        // When
        List<ExecutionEvent> result = eventService.getEventsByRunId(runId);

        // Then
        assertThat(result).hasSize(2);
    }

    @Test
    @DisplayName("getEventsByRunIdAndStep should return events for run and step")
    void getEventsByRunIdAndStep_shouldReturnEvents() {
        // Given
        String runId = "run_001";
        String stepId = "step_1";
        List<ExecutionEvent> events = List.of(
                TestDataFactory.createExecutionEvent("evt_1", runId, "EVENT_1")
        );
        when(eventRepository.findByRunIdAndStepIdOrderByTimestampAsc(runId, stepId)).thenReturn(events);

        // When
        List<ExecutionEvent> result = eventService.getEventsByRunIdAndStep(runId, stepId);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getRecentEvents should return limited events")
    void getRecentEvents_shouldReturnLimitedEvents() {
        // Given
        String runId = "run_001";
        int limit = 5;
        List<ExecutionEvent> events = List.of(
                TestDataFactory.createExecutionEvent("evt_1", runId, "EVENT_1")
        );
        when(eventRepository.findRecentEventsByRunId(eq(runId), any(PageRequest.class))).thenReturn(events);

        // When
        List<ExecutionEvent> result = eventService.getRecentEvents(runId, limit);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getEventsSince should return events after timestamp")
    void getEventsSince_shouldReturnEvents() {
        // Given
        String runId = "run_001";
        LocalDateTime since = LocalDateTime.now().minusHours(1);
        List<ExecutionEvent> events = List.of(
                TestDataFactory.createExecutionEvent("evt_1", runId, "EVENT_1")
        );
        when(eventRepository.findEventsByRunIdSince(runId, since)).thenReturn(events);

        // When
        List<ExecutionEvent> result = eventService.getEventsSince(runId, since);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getEventsByType should return events of specific type")
    void getEventsByType_shouldReturnEvents() {
        // Given
        String runId = "run_001";
        String eventType = "STEP_STARTED";
        List<ExecutionEvent> events = List.of(
                TestDataFactory.createExecutionEvent("evt_1", runId, eventType)
        );
        when(eventRepository.findByRunIdAndEventTypeOrderByTimestampAsc(runId, eventType)).thenReturn(events);

        // When
        List<ExecutionEvent> result = eventService.getEventsByType(runId, eventType);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getEventsBySeverity should return events of specific severity")
    void getEventsBySeverity_shouldReturnEvents() {
        // Given
        String severity = "ERROR";
        int limit = 10;
        List<ExecutionEvent> events = List.of(
                TestDataFactory.createExecutionEvent("evt_1", "run_001", "EVENT_1")
        );
        when(eventRepository.findEventsBySeverity(eq(severity), any(PageRequest.class))).thenReturn(events);

        // When
        List<ExecutionEvent> result = eventService.getEventsBySeverity(severity, limit);

        // Then
        assertThat(result).hasSize(1);
    }

    @Test
    @DisplayName("getEventCount should return count of events")
    void getEventCount_shouldReturnCount() {
        // Given
        String runId = "run_001";
        when(eventRepository.countByRunId(runId)).thenReturn(5L);

        // When
        long count = eventService.getEventCount(runId);

        // Then
        assertThat(count).isEqualTo(5);
    }

    @Test
    @DisplayName("getEventCountByType should return count of events by type")
    void getEventCountByType_shouldReturnCount() {
        // Given
        String runId = "run_001";
        String eventType = "STEP_STARTED";
        when(eventRepository.countByRunIdAndEventType(runId, eventType)).thenReturn(3L);

        // When
        long count = eventService.getEventCountByType(runId, eventType);

        // Then
        assertThat(count).isEqualTo(3);
    }

    @Test
    @DisplayName("deleteEventsByRunId should delete events for run")
    void deleteEventsByRunId_shouldDeleteEvents() {
        // Given
        String runId = "run_001";
        doNothing().when(eventRepository).deleteByRunId(runId);

        // When
        eventService.deleteEventsByRunId(runId);

        // Then
        verify(eventRepository).deleteByRunId(runId);
    }

    // ==================== Edge case tests ====================

    @Test
    @DisplayName("recordEvent should generate unique eventId")
    void recordEvent_shouldGenerateUniqueEventId() {
        // Given
        String runId = "run_001";
        String eventType = "TEST_EVENT";
        String eventData = "test data";

        when(eventRepository.save(any(ExecutionEvent.class))).thenAnswer(invocation -> {
            ExecutionEvent event = invocation.getArgument(0);
            event.setId(1L);
            return event;
        });

        // When
        ExecutionEvent result1 = eventService.recordEvent(runId, eventType, eventData);
        ExecutionEvent result2 = eventService.recordEvent(runId, eventType, eventData);

        // Then
        assertThat(result1.getEventId()).isNotNull();
        assertThat(result2.getEventId()).isNotNull();
        assertThat(result1.getEventId()).isNotEqualTo(result2.getEventId());
    }

    @Test
    @DisplayName("getEventsByRunId should return empty list when no events")
    void getEventsByRunId_shouldReturnEmptyList() {
        // Given
        String runId = "run_001";
        when(eventRepository.findByRunIdOrderByTimestampAsc(runId)).thenReturn(List.of());

        // When
        List<ExecutionEvent> result = eventService.getEventsByRunId(runId);

        // Then
        assertThat(result).isEmpty();
    }
}
