package com.driftwatch.core.snapshot;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Polls all targets on a fixed delay. {@code fixedDelay} (not {@code fixedRate}) means the next run
 * starts N ms after the previous one finishes, so a slow source can never pile up overlapping runs.
 */
@Component
public class CaptureScheduler {

    private final CaptureService captureService;

    public CaptureScheduler(CaptureService captureService) {
        this.captureService = captureService;
    }

    @Scheduled(fixedDelayString = "${driftwatch.poll-interval-ms:30000}",
            initialDelayString = "${driftwatch.initial-delay-ms:5000}")
    public void poll() {
        captureService.captureAll();
    }
}
