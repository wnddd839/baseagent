package com.baseagent.repository;

import com.baseagent.model.ExecutionEvent;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface ExecutionEventRepository extends JpaRepository<ExecutionEvent, Long> {

    Optional<ExecutionEvent> findByEventId(String eventId);

    List<ExecutionEvent> findByRunIdOrderByTimestampAsc(String runId);

    List<ExecutionEvent> findByRunIdAndStepIdOrderByTimestampAsc(String runId, String stepId);

    List<ExecutionEvent> findByRunIdAndEventTypeOrderByTimestampAsc(String runId, String eventType);

    @Query("SELECT e FROM ExecutionEvent e WHERE e.runId = :runId ORDER BY e.timestamp DESC")
    List<ExecutionEvent> findRecentEventsByRunId(@Param("runId") String runId, Pageable pageable);

    @Query("SELECT e FROM ExecutionEvent e WHERE e.runId = :runId AND e.timestamp >= :since ORDER BY e.timestamp ASC")
    List<ExecutionEvent> findEventsByRunIdSince(@Param("runId") String runId, @Param("since") LocalDateTime since);

    @Query("SELECT e FROM ExecutionEvent e WHERE e.severity = :severity ORDER BY e.timestamp DESC")
    List<ExecutionEvent> findEventsBySeverity(@Param("severity") String severity, Pageable pageable);

    long countByRunId(String runId);

    long countByRunIdAndEventType(String runId, String eventType);
    
    // 添加批量删除方法，避免资源泄漏
    void deleteByRunId(String runId);
}