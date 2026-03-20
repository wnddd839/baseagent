package com.baseagent.service;

import com.baseagent.model.ExecutionEvent;
import com.baseagent.repository.ExecutionEventRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Service
@Slf4j
public class EventService {

    @Autowired
    private ExecutionEventRepository eventRepository;

    @Autowired
    private ObjectMapper objectMapper;

    @Transactional
    public ExecutionEvent recordEvent(String runId, String eventType, String eventData) {
        return recordEvent(runId, null, eventType, eventData, ExecutionEvent.SEVERITY_INFO);
    }

    @Transactional
    public ExecutionEvent recordEvent(String runId, String stepId, String eventType, String eventData) {
        return recordEvent(runId, stepId, eventType, eventData, ExecutionEvent.SEVERITY_INFO);
    }

    @Transactional
    public ExecutionEvent recordEvent(String runId, String stepId, String eventType, String eventData, String severity) {
        String eventId = "evt_" + UUID.randomUUID().toString().substring(0, 8);
        
        ExecutionEvent event = ExecutionEvent.builder()
                .eventId(eventId)
                .runId(runId)
                .stepId(stepId)
                .eventType(eventType)
                .eventData(eventData)
                .severity(severity)
                .timestamp(LocalDateTime.now())
                .build();

        ExecutionEvent savedEvent = eventRepository.save(event);
        log.debug("Recorded event: {} for run: {} step: {}", eventType, runId, stepId);
        return savedEvent;
    }

    @Transactional
    public ExecutionEvent recordEventWithMap(String runId, String stepId, String eventType, Map<String, Object> data) {
        try {
            String eventData = objectMapper.writeValueAsString(data);
            return recordEvent(runId, stepId, eventType, eventData);
        } catch (JsonProcessingException e) {
            log.error("Failed to serialize event data: {}", e.getMessage());
            return recordEvent(runId, stepId, eventType, "{\"error\": \"Failed to serialize data\"}", ExecutionEvent.SEVERITY_ERROR);
        }
    }

    public List<ExecutionEvent> getEventsByRunId(String runId) {
        return eventRepository.findByRunIdOrderByTimestampAsc(runId);
    }

    public List<ExecutionEvent> getEventsByRunIdAndStep(String runId, String stepId) {
        return eventRepository.findByRunIdAndStepIdOrderByTimestampAsc(runId, stepId);
    }

    public List<ExecutionEvent> getRecentEvents(String runId, int limit) {
        return eventRepository.findRecentEventsByRunId(runId, PageRequest.of(0, limit));
    }

    public List<ExecutionEvent> getEventsSince(String runId, LocalDateTime since) {
        return eventRepository.findEventsByRunIdSince(runId, since);
    }

    public List<ExecutionEvent> getEventsByType(String runId, String eventType) {
        return eventRepository.findByRunIdAndEventTypeOrderByTimestampAsc(runId, eventType);
    }

    public List<ExecutionEvent> getEventsBySeverity(String severity, int limit) {
        return eventRepository.findEventsBySeverity(severity, PageRequest.of(0, limit));
    }

    public long getEventCount(String runId) {
        return eventRepository.countByRunId(runId);
    }

    public long getEventCountByType(String runId, String eventType) {
        return eventRepository.countByRunIdAndEventType(runId, eventType);
    }

    @Transactional
    public void deleteEventsByRunId(String runId) {
        // 使用批量删除方法，避免将所有事件加载到内存中
        eventRepository.deleteByRunId(runId);
        log.info("Deleted events for run: {}", runId);
    }

    // Convenience methods for common events
    @Transactional
    public ExecutionEvent recordRunCreated(String runId, String userInput) {
        Map<String, Object> data = new HashMap<>();
        data.put("userInput", userInput);
        return recordEventWithMap(runId, null, ExecutionEvent.EVENT_RUN_CREATED, data);
    }

    @Transactional
    public ExecutionEvent recordRunStarted(String runId, String systemId) {
        Map<String, Object> data = new HashMap<>();
        data.put("systemId", systemId);
        return recordEventWithMap(runId, null, ExecutionEvent.EVENT_RUN_STARTED, data);
    }

    @Transactional
    public ExecutionEvent recordRunCompleted(String runId, String outcome) {
        Map<String, Object> data = new HashMap<>();
        data.put("outcome", outcome);
        return recordEventWithMap(runId, null, ExecutionEvent.EVENT_RUN_COMPLETED, data);
    }

    @Transactional
    public ExecutionEvent recordRunFailed(String runId, String error) {
        Map<String, Object> data = new HashMap<>();
        data.put("error", error);
        return recordEventWithMap(runId, null, ExecutionEvent.EVENT_RUN_FAILED, data);
    }

    @Transactional
    public ExecutionEvent recordPlanCreated(String runId, String planId, int stepCount) {
        Map<String, Object> data = new HashMap<>();
        data.put("planId", planId);
        data.put("stepCount", stepCount);
        return recordEventWithMap(runId, null, ExecutionEvent.EVENT_PLAN_CREATED, data);
    }

    @Transactional
    public ExecutionEvent recordStepStarted(String runId, String stepId, String systemId, String action) {
        Map<String, Object> data = new HashMap<>();
        data.put("systemId", systemId);
        data.put("action", action);
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_STEP_STARTED, data);
    }

    @Transactional
    public ExecutionEvent recordStepCompleted(String runId, String stepId, Map<String, Object> result) {
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_STEP_COMPLETED, result);
    }

    @Transactional
    public ExecutionEvent recordStepFailed(String runId, String stepId, String error) {
        Map<String, Object> data = new HashMap<>();
        data.put("error", error);
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_STEP_FAILED, data);
    }

    @Transactional
    public ExecutionEvent recordStepAwaitingApproval(String runId, String stepId, String approvalId, String reason) {
        Map<String, Object> data = new HashMap<>();
        data.put("approvalId", approvalId);
        data.put("reason", reason);
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_STEP_AWAITING_APPROVAL, data);
    }

    // Additional convenience methods for test compatibility
    @Transactional
    public ExecutionEvent recordRunApproved(String runId, String stepId, String approvalId) {
        Map<String, Object> data = new HashMap<>();
        data.put("approvalId", approvalId);
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_RUN_APPROVED, data);
    }

    @Transactional
    public ExecutionEvent recordRunRejected(String runId, String stepId, String approvalId) {
        Map<String, Object> data = new HashMap<>();
        data.put("approvalId", approvalId);
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_RUN_REJECTED, data);
    }

    @Transactional
    public ExecutionEvent recordRunResumed(String runId, String stepId, String reason) {
        Map<String, Object> data = new HashMap<>();
        data.put("reason", reason);
        return recordEventWithMap(runId, stepId, ExecutionEvent.EVENT_RUN_RESUMED, data);
    }
}