package com.orchestrator.worker;

import com.orchestrator.model.Task;
import com.orchestrator.model.TaskStatus;
import com.orchestrator.repository.TaskRepository;
import com.orchestrator.service.EventPublisher;
import com.orchestrator.service.TaskExecutionService;
import com.orchestrator.service.TaskSubmissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.stream.StreamListener;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

@Component
@RequiredArgsConstructor
@Slf4j
public class TaskStreamListener implements StreamListener<String, MapRecord<String, String, String>> {

    private final TaskRepository taskRepository;
    private final TaskExecutionService executionService;
    private final TaskSubmissionService submissionService;
    private final RetryScheduler retryScheduler;
    private final EventPublisher eventPublisher;
    private final StringRedisTemplate redisTemplate;

    @Value("${orchestrator.stream.name}")
    private String streamName;

    @Value("${orchestrator.stream.group}")
    private String consumerGroup;

    @Value("${orchestrator.worker.consumer-name}")
    private String consumerName;

    @Override
    public void onMessage(MapRecord<String, String, String> message) {
        String taskId = message.getValue().get("taskId");
        log.info("[{}] Received message for task {}", consumerName, taskId);

        Optional<Task> optionalTask = taskRepository.findById(UUID.fromString(taskId));
        if (optionalTask.isEmpty()) {
            log.error("Task {} not found in database — acknowledging and skipping", taskId);
            acknowledge(message);
            return;
        }

        Task task = optionalTask.get();

        // Idempotency check: skip if already in a terminal state
        if (task.getStatus() == TaskStatus.COMPLETED || task.getStatus() == TaskStatus.DEAD_LETTER) {
            log.info("Task {} already in terminal state {}. Skipping.", taskId, task.getStatus());
            acknowledge(message);
            return;
        }

        try {
            // 1. Mark as PROCESSING
            task.setStatus(TaskStatus.PROCESSING);
            task.setAssignedWorker(consumerName);
            task.setStartedAt(Instant.now());
            task.setErrorMessage(null);
            taskRepository.save(task);
            eventPublisher.publishTaskEvent("TASK_PROCESSING", submissionService.toResponse(task));

            // 2. Execute the work
            executionService.execute(task);

            // 3. Mark as COMPLETED
            task.setStatus(TaskStatus.COMPLETED);
            task.setCompletedAt(Instant.now());
            taskRepository.save(task);
            eventPublisher.publishTaskEvent("TASK_COMPLETED", submissionService.toResponse(task));

            // 4. Acknowledge (remove from PEL)
            acknowledge(message);

            log.info("[{}] Task {} completed successfully", consumerName, taskId);

        } catch (Exception e) {
            log.error("[{}] Task {} failed: {}", consumerName, taskId, e.getMessage());
            handleFailure(task, e, message);
        }
    }

    private void handleFailure(Task task, Exception e, MapRecord<String, String, String> message) {
        task.setErrorMessage(e.getMessage());

        if (task.getRetryCount() < task.getMaxRetries()) {
            // Schedule a retry with exponential backoff
            retryScheduler.scheduleRetry(task);
            log.info("Task {} scheduled for retry #{}", task.getId(), task.getRetryCount());
        } else {
            // Move to Dead Letter Queue
            retryScheduler.moveToDLQ(task, e.getMessage());
            log.warn("Task {} moved to DLQ after {} retries", task.getId(), task.getMaxRetries());
        }

        // Acknowledge this message (retry will come from a new stream entry)
        acknowledge(message);
    }

    private void acknowledge(MapRecord<String, String, String> message) {
        try {
            redisTemplate.opsForStream().acknowledge(streamName, consumerGroup, message.getId());
        } catch (Exception e) {
            log.error("Failed to acknowledge message {}: {}", message.getId(), e.getMessage());
        }
    }
}
