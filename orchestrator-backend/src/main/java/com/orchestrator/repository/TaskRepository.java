package com.orchestrator.repository;

import com.orchestrator.model.Task;
import com.orchestrator.model.TaskStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface TaskRepository extends JpaRepository<Task, UUID> {

    List<Task> findTop100ByOrderByCreatedAtDesc();

    long countByStatus(TaskStatus status);

    long countByStatusAndCompletedAtAfter(TaskStatus status, Instant after);

    long countByStatusIn(List<TaskStatus> statuses);

    @Query("SELECT t.assignedWorker, COUNT(t) FROM Task t " +
           "WHERE t.status = :status AND t.assignedWorker IS NOT NULL " +
           "GROUP BY t.assignedWorker")
    List<Object[]> findWorkerCountsByStatus(@Param("status") TaskStatus status);

    List<Task> findByStatus(TaskStatus status);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.completedAt > :since")
    long countCompletedSince(@Param("since") Instant since);

    @Query("SELECT COUNT(t) FROM Task t WHERE t.status = 'DEAD_LETTER' AND t.updatedAt > :since")
    long countDeadLetterSince(@Param("since") Instant since);
}
