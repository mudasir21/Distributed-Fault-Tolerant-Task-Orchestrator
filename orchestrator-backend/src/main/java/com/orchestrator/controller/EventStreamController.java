package com.orchestrator.controller;

import com.orchestrator.service.EventPublisher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/events")
@RequiredArgsConstructor
@Slf4j
public class EventStreamController {

    private final EventPublisher eventPublisher;

    /**
     * SSE endpoint for real-time task lifecycle events.
     * Events: CONNECTED, TASK_CREATED, TASK_PROCESSING, TASK_COMPLETED,
     *         TASK_RETRY_SCHEDULED, TASK_REQUEUED, TASK_DEAD_LETTER, METRICS_UPDATE
     */
    @GetMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream() {
        log.info("New SSE client connecting...");
        return eventPublisher.subscribe();
    }
}
