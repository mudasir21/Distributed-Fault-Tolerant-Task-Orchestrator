package com.orchestrator.model;

public enum TaskStatus {
    PENDING,
    QUEUED,
    PROCESSING,
    COMPLETED,
    RETRY_SCHEDULED,
    DEAD_LETTER
}
