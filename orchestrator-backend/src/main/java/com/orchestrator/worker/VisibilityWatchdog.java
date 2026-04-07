package com.orchestrator.worker;

import com.orchestrator.model.Task;
import com.orchestrator.model.TaskStatus;
import com.orchestrator.repository.TaskRepository;
import com.orchestrator.service.EventPublisher;
import com.orchestrator.service.TaskSubmissionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.connection.stream.PendingMessage;
import org.springframework.data.redis.connection.stream.PendingMessages;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.HashMap;
import java.util.Map;

@Component
@RequiredArgsConstructor
@Slf4j
public class VisibilityWatchdog {

    private final StringRedisTemplate redisTemplate;
    private final TaskRepository taskRepository;
    private final EventPublisher eventPublisher;
    private final TaskSubmissionService submissionService;

    @Value("${orchestrator.stream.name}")
    private String streamName;

    @Value("${orchestrator.stream.group}")
    private String consumerGroup;

    @Value("${orchestrator.worker.consumer-name}")
    private String consumerName;

    @Value("${orchestrator.worker.visibility-timeout-ms}")
    private long visibilityTimeoutMs;

    /**
     * Runs every 10 seconds.
     * Inspects the Pending Entries List (PEL) for messages that have been
     * claimed but not acknowledged within the visibility timeout.
     * 
     * This handles the case where a worker crashes or hangs mid-task:
     * the message is reclaimed and re-delivered to a healthy consumer.
     */
    @Scheduled(fixedDelay = 10000)
    public void reclaimStaleTasks() {
        try {
            PendingMessages pendingMessages = redisTemplate.opsForStream()
                    .pending(streamName, consumerGroup);

            if (pendingMessages == null || pendingMessages.size() == 0) {
                return;
            }

            for (PendingMessage pending : pendingMessages) {
                long elapsedMs = pending.getElapsedTimeSinceLastDelivery().toMillis();

                if (elapsedMs > visibilityTimeoutMs) {
                    log.warn("Stale message detected: id={}, consumer={}, elapsed={}ms, deliveries={}",
                            pending.getId(), pending.getConsumerName(),
                            elapsedMs, pending.getTotalDeliveryCount());

                    // Claim the message for this consumer
                    try {
                        redisTemplate.opsForStream().claim(
                                streamName,
                                consumerGroup,
                                consumerName,
                                Duration.ofMillis(visibilityTimeoutMs),
                                pending.getId()
                        );

                        log.info("Reclaimed stale message {} from consumer {}",
                                pending.getId(), pending.getConsumerName());

                    } catch (Exception e) {
                        log.error("Failed to reclaim message {}: {}",
                                pending.getId(), e.getMessage());
                    }
                }
            }
        } catch (Exception e) {
            log.debug("Visibility watchdog check skipped: {}", e.getMessage());
        }
    }

    /**
     * Runs every 30 seconds.
     * Sweeps for tasks stuck in PENDING state (persisted but never enqueued to Redis).
     * This handles the case where Redis was down during task submission.
     */
    @Scheduled(fixedDelay = 30000)
    public void recoverPendingTasks() {
        try {
            var pendingTasks = taskRepository.findByStatus(TaskStatus.PENDING);

            for (Task task : pendingTasks) {
                long ageMs = java.time.Duration.between(task.getCreatedAt(), java.time.Instant.now()).toMillis();

                // Only recover tasks older than 30 seconds (give normal flow time to complete)
                if (ageMs > 30000) {
                    log.warn("Recovering stuck PENDING task {}, age={}ms", task.getId(), ageMs);

                    Map<String, String> fields = new HashMap<>();
                    fields.put("taskId", task.getId().toString());
                    fields.put("type", task.getType().name());
                    fields.put("isRetry", "false");

                    redisTemplate.opsForStream().add(streamName, fields);

                    task.setStatus(TaskStatus.QUEUED);
                    taskRepository.save(task);

                    eventPublisher.publishTaskEvent("TASK_REQUEUED", submissionService.toResponse(task));

                    log.info("Recovered task {} from PENDING to QUEUED", task.getId());
                }
            }
        } catch (Exception e) {
            log.debug("Pending task recovery skipped: {}", e.getMessage());
        }
    }
}
