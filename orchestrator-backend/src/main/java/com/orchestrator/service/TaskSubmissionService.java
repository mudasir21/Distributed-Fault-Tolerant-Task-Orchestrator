package com.orchestrator.service;

import com.orchestrator.dto.TaskResponse;
import com.orchestrator.dto.TaskSubmitRequest;
import com.orchestrator.model.Task;
import com.orchestrator.model.TaskStatus;
import com.orchestrator.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.RecordId;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class TaskSubmissionService {

    private final TaskRepository taskRepository;
    private final StringRedisTemplate redisTemplate;
    private final EventPublisher eventPublisher;

    @Value("${orchestrator.stream.name}")
    private String streamName;

    public List<TaskResponse> submitTasks(TaskSubmitRequest request) {
        int count = Math.max(1, Math.min(request.getCount(), 100)); // Cap at 100
        List<TaskResponse> responses = new ArrayList<>();

        for (int i = 0; i < count; i++) {
            TaskResponse response = submitSingleTask(request);
            responses.add(response);
        }

        return responses;
    }

    private TaskResponse submitSingleTask(TaskSubmitRequest request) {
        UUID taskId = UUID.randomUUID();

        // 1. Persist with PENDING status (safety net if Redis is down)
        Task task = Task.builder()
                .id(taskId)
                .type(request.getType())
                .status(TaskStatus.PENDING)
                .payload(request.getPayload())
                .retryCount(0)
                .maxRetries(5)
                .build();

        taskRepository.save(task);
        log.info("Task {} persisted with status PENDING", taskId);

        // 2. Push to Redis Stream
        try {
            Map<String, String> fields = new HashMap<>();
            fields.put("taskId", taskId.toString());
            fields.put("type", request.getType().name());
            fields.put("isRetry", "false");

            RecordId recordId = redisTemplate.opsForStream()
                    .add(streamName, fields);

            // 3. Update status to QUEUED
            task.setStatus(TaskStatus.QUEUED);
            taskRepository.save(task);

            log.info("Task {} enqueued to stream '{}' with recordId={}", taskId, streamName, recordId);

            // 4. Broadcast SSE event
            eventPublisher.publishTaskEvent("TASK_CREATED", toResponse(task));

        } catch (Exception e) {
            log.error("Failed to enqueue task {} to Redis: {}", taskId, e.getMessage());
            // Task remains PENDING — recovery sweep will pick it up
        }

        return toResponse(task);
    }

    public List<TaskResponse> getRecentTasks() {
        return taskRepository.findTop100ByOrderByCreatedAtDesc()
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public Optional<TaskResponse> getTask(UUID id) {
        return taskRepository.findById(id).map(this::toResponse);
    }

    public Optional<TaskResponse> retryDeadLetterTask(UUID id) {
        return taskRepository.findById(id)
                .filter(t -> t.getStatus() == TaskStatus.DEAD_LETTER)
                .map(task -> {
                    task.setRetryCount(0);
                    task.setStatus(TaskStatus.PENDING);
                    task.setErrorMessage(null);
                    task.setAssignedWorker(null);
                    task.setStartedAt(null);
                    task.setCompletedAt(null);
                    taskRepository.save(task);

                    // Re-enqueue
                    Map<String, String> fields = new HashMap<>();
                    fields.put("taskId", task.getId().toString());
                    fields.put("type", task.getType().name());
                    fields.put("isRetry", "true");
                    redisTemplate.opsForStream().add(streamName, fields);

                    task.setStatus(TaskStatus.QUEUED);
                    taskRepository.save(task);

                    eventPublisher.publishTaskEvent("TASK_REQUEUED", toResponse(task));
                    return toResponse(task);
                });
    }

    public TaskResponse toResponse(Task task) {
        return TaskResponse.builder()
                .id(task.getId())
                .type(task.getType())
                .status(task.getStatus())
                .payload(task.getPayload())
                .retryCount(task.getRetryCount())
                .maxRetries(task.getMaxRetries())
                .assignedWorker(task.getAssignedWorker())
                .errorMessage(task.getErrorMessage())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .startedAt(task.getStartedAt())
                .completedAt(task.getCompletedAt())
                .build();
    }
}
