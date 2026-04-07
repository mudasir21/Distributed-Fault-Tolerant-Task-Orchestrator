package com.orchestrator.service;

import com.orchestrator.dto.DashboardMetrics;
import com.orchestrator.model.TaskStatus;
import com.orchestrator.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class MetricsService {

    private final TaskRepository taskRepository;
    private final EventPublisher eventPublisher;

    @Value("${orchestrator.metrics.window-minutes}")
    private int windowMinutes;

    public DashboardMetrics getCurrentMetrics() {
        Instant windowStart = Instant.now().minus(windowMinutes, ChronoUnit.MINUTES);

        long completedInWindow = taskRepository.countCompletedSince(windowStart);
        long deadLetterInWindow = taskRepository.countDeadLetterSince(windowStart);
        long totalProcessed = completedInWindow + deadLetterInWindow;

        double throughput = (double) completedInWindow / windowMinutes;
        double failureRate = totalProcessed > 0
                ? (double) deadLetterInWindow / totalProcessed * 100.0
                : 0.0;

        long queuedCount = taskRepository.countByStatus(TaskStatus.QUEUED);
        long pendingCount = taskRepository.countByStatus(TaskStatus.PENDING);
        long queueDepth = queuedCount + pendingCount;

        // Build active workers map
        Map<String, Long> activeWorkers = new LinkedHashMap<>();
        taskRepository.findWorkerCountsByStatus(TaskStatus.PROCESSING)
                .forEach(row -> activeWorkers.put((String) row[0], (Long) row[1]));

        return DashboardMetrics.builder()
                .totalTasks(taskRepository.count())
                .pendingCount(pendingCount)
                .queuedCount(queuedCount)
                .processingCount(taskRepository.countByStatus(TaskStatus.PROCESSING))
                .completedCount(taskRepository.countByStatus(TaskStatus.COMPLETED))
                .retryScheduledCount(taskRepository.countByStatus(TaskStatus.RETRY_SCHEDULED))
                .deadLetterCount(taskRepository.countByStatus(TaskStatus.DEAD_LETTER))
                .throughputPerMinute(Math.round(throughput * 10.0) / 10.0)
                .failureRatePercent(Math.round(failureRate * 10.0) / 10.0)
                .queueDepth(queueDepth)
                .activeWorkers(activeWorkers)
                .build();
    }

    /**
     * Periodically push metrics to all connected SSE clients.
     */
    @Scheduled(fixedDelay = 3000)
    public void broadcastMetrics() {
        if (eventPublisher.getActiveConnectionCount() > 0) {
            DashboardMetrics metrics = getCurrentMetrics();
            eventPublisher.publishMetricsEvent(metrics);
        }
    }
}
