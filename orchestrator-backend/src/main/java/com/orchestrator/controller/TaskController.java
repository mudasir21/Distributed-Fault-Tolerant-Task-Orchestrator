package com.orchestrator.controller;

import com.orchestrator.dto.DashboardMetrics;
import com.orchestrator.dto.TaskResponse;
import com.orchestrator.dto.TaskSubmitRequest;
import com.orchestrator.service.MetricsService;
import com.orchestrator.service.TaskSubmissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
public class TaskController {

    private final TaskSubmissionService taskSubmissionService;
    private final MetricsService metricsService;

    /**
     * Submit one or more tasks for processing.
     * Returns 202 Accepted — the task is queued, not yet processed.
     */
    @PostMapping("/tasks")
    public ResponseEntity<List<TaskResponse>> submitTask(@RequestBody TaskSubmitRequest request) {
        log.info("Received task submission: type={}, count={}", request.getType(), request.getCount());
        List<TaskResponse> responses = taskSubmissionService.submitTasks(request);
        return ResponseEntity.status(HttpStatus.ACCEPTED).body(responses);
    }

    /**
     * Get the 100 most recent tasks, ordered by creation time descending.
     */
    @GetMapping("/tasks")
    public ResponseEntity<List<TaskResponse>> getRecentTasks() {
        return ResponseEntity.ok(taskSubmissionService.getRecentTasks());
    }

    /**
     * Get a single task by ID.
     */
    @GetMapping("/tasks/{id}")
    public ResponseEntity<TaskResponse> getTask(@PathVariable UUID id) {
        return taskSubmissionService.getTask(id)
                .map(ResponseEntity::ok)
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Retry a task that is in the Dead Letter Queue.
     * Resets retry count and re-enqueues it.
     */
    @PostMapping("/tasks/{id}/retry")
    public ResponseEntity<TaskResponse> retryTask(@PathVariable UUID id) {
        log.info("Manual retry requested for task {}", id);
        return taskSubmissionService.retryDeadLetterTask(id)
                .map(r -> ResponseEntity.status(HttpStatus.ACCEPTED).body(r))
                .orElse(ResponseEntity.notFound().build());
    }

    /**
     * Get current dashboard metrics.
     */
    @GetMapping("/metrics")
    public ResponseEntity<DashboardMetrics> getMetrics() {
        return ResponseEntity.ok(metricsService.getCurrentMetrics());
    }
}
