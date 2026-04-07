package com.orchestrator.worker;

import com.orchestrator.model.Task;
import com.orchestrator.model.TaskStatus;
import com.orchestrator.repository.TaskRepository;
import com.orchestrator.service.EventPublisher;
import com.orchestrator.service.TaskSubmissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

@Component
@RequiredArgsConstructor
@Slf4j
public class RetryScheduler {

    private static final String RETRY_ZSET = "task-retry-queue";

    private final TaskRepository taskRepository;
    private final StringRedisTemplate redisTemplate;
    private final EventPublisher eventPublisher;
    private final TaskSubmissionService submissionService;

    @Value("${orchestrator.stream.name}")
    private String streamName;

    @Value("${orchestrator.worker.base-retry-delay-ms}")
    private long baseRetryDelayMs;

    /**
     * Schedule a failed task for retry using exponential backoff with jitter.
     * Delay = baseDelay * 2^retryCount + random jitter (0-500ms)
     */
    public void scheduleRetry(Task task) {
        task.setRetryCount(task.getRetryCount() + 1);
        task.setStatus(TaskStatus.RETRY_SCHEDULED);
        task.setAssignedWorker(null);
        taskRepository.save(task);

        // Exponential backoff: 1s, 2s, 4s, 8s, 16s + jitter
        long delayMs = (long) (baseRetryDelayMs * Math.pow(2, task.getRetryCount()))
                + ThreadLocalRandom.current().nextLong(500);
        double retryAtTimestamp = System.currentTimeMillis() + delayMs;

        redisTemplate.opsForZSet().add(RETRY_ZSET, task.getId().toString(), retryAtTimestamp);

        log.info("Task {} retry #{} scheduled in {}ms (backoff: 2^{} * {}ms + jitter)",
                task.getId(), task.getRetryCount(), delayMs, task.getRetryCount(), baseRetryDelayMs);

        eventPublisher.publishTaskEvent("TASK_RETRY_SCHEDULED", submissionService.toResponse(task));
    }

    /**
     * Runs every 2 seconds — promotes tasks whose backoff timer has expired
     * back into the main Redis Stream for re-processing.
     */
    @Scheduled(fixedDelay = 2000)
    public void promoteDueRetries() {
        double now = System.currentTimeMillis();
        Set<String> dueTaskIds = redisTemplate.opsForZSet().rangeByScore(RETRY_ZSET, 0, now);

        if (dueTaskIds == null || dueTaskIds.isEmpty()) {
            return;
        }

        for (String taskId : dueTaskIds) {
            try {
                // Re-enqueue into the main Redis Stream
                Map<String, String> fields = new HashMap<>();
                fields.put("taskId", taskId);
                fields.put("isRetry", "true");

                // Look up the task type
                taskRepository.findById(UUID.fromString(taskId)).ifPresent(task -> {
                    fields.put("type", task.getType().name());
                    task.setStatus(TaskStatus.QUEUED);
                    taskRepository.save(task);
                    eventPublisher.publishTaskEvent("TASK_REQUEUED", submissionService.toResponse(task));
                });

                redisTemplate.opsForStream().add(streamName, fields);
                redisTemplate.opsForZSet().remove(RETRY_ZSET, taskId);

                log.info("Promoted retry task {} back to main stream", taskId);

            } catch (Exception e) {
                log.error("Failed to promote retry task {}: {}", taskId, e.getMessage());
            }
        }
    }

    /**
     * Move a task to the Dead Letter Queue when all retries are exhausted.
     */
    public void moveToDLQ(Task task, String error) {
        task.setStatus(TaskStatus.DEAD_LETTER);
        task.setErrorMessage(error);
        task.setCompletedAt(Instant.now());
        task.setAssignedWorker(null);
        taskRepository.save(task);

        // Also push to a Redis list for visibility
        redisTemplate.opsForList().leftPush("dead-letter-queue", task.getId().toString());

        log.warn("Task {} moved to Dead Letter Queue after {} retries. Error: {}",
                task.getId(), task.getMaxRetries(), error);

        eventPublisher.publishTaskEvent("TASK_DEAD_LETTER", submissionService.toResponse(task));
    }
}
