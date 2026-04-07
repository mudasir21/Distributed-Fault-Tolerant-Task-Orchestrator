package com.orchestrator.dto;

import com.orchestrator.model.TaskType;
import lombok.Data;

@Data
public class TaskSubmitRequest {
    private TaskType type;
    private String payload;
    private int count = 1; // For batch submissions
}
