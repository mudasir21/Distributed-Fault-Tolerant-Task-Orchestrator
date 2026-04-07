package com.orchestrator.dto;

import com.orchestrator.model.TaskStatus;
import com.orchestrator.model.TaskType;
import lombok.Builder;
import lombok.Data;

import java.time.Instant;
import java.util.UUID;

@Data
@Builder
public class TaskResponse {
    private UUID id;
    private TaskType type;
    private TaskStatus status;
    private String payload;
    private int retryCount;
    private int maxRetries;
    private String assignedWorker;
    private String errorMessage;
    private Instant createdAt;
    private Instant updatedAt;
    private Instant startedAt;
    private Instant completedAt;
}
