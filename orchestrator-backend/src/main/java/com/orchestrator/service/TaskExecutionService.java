package com.orchestrator.service;

import com.orchestrator.model.Task;
import com.orchestrator.model.TaskType;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.concurrent.ThreadLocalRandom;

@Service
@Slf4j
public class TaskExecutionService {

    /**
     * Executes the simulated work for a task.
     * This is where real business logic (video transcoding, email dispatch, etc.) would go.
     */
    public void execute(Task task) throws Exception {
        log.info("Executing task {} of type {}", task.getId(), task.getType());

        switch (task.getType()) {
            case SIMULATE_SUCCESS -> {
                // Simulate a successful task that takes 1-3 seconds
                long duration = 1000 + ThreadLocalRandom.current().nextLong(2000);
                Thread.sleep(duration);
                log.info("Task {} completed successfully in {}ms", task.getId(), duration);
            }

            case SIMULATE_FAILURE -> {
                // Simulate work then throw an exception
                Thread.sleep(500 + ThreadLocalRandom.current().nextLong(1000));
                throw new RuntimeException(
                        "Simulated 3rd-party API failure: Service temporarily unavailable (HTTP 503)");
            }

            case SIMULATE_LATENCY -> {
                // Simulate a very long-running task (10-35 seconds)
                // May trigger visibility timeout if > 30s!
                long duration = 10000 + ThreadLocalRandom.current().nextLong(25000);
                log.warn("Task {} starting with high latency simulation: {}ms", task.getId(), duration);
                Thread.sleep(duration);
                log.info("Task {} completed after long latency: {}ms", task.getId(), duration);
            }

            default -> {
                log.warn("Unknown task type: {} for task {}", task.getType(), task.getId());
                throw new IllegalArgumentException("Unknown task type: " + task.getType());
            }
        }
    }
}
