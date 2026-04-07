package com.orchestrator.dto;

import lombok.Builder;
import lombok.Data;

import java.util.Map;

@Data
@Builder
public class DashboardMetrics {
    private long totalTasks;
    private long pendingCount;
    private long queuedCount;
    private long processingCount;
    private long completedCount;
    private long retryScheduledCount;
    private long deadLetterCount;
    private double throughputPerMinute;
    private double failureRatePercent;
    private long queueDepth;
    private Map<String, Long> activeWorkers; // workerName -> taskCount
}
