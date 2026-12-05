package com.driftwatch.core.timeline;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Consumes {@code driftwatch.events} from Kafka and pushes each event to connected browsers via
 * Server-Sent Events, so the UI timeline updates live.
 * <p>
 * Every app instance uses its own random consumer group, so <i>each</i> instance receives
 * <i>every</i> event (broadcast) and can serve its own SSE clients. A shared group would split
 * events between instances (work-queue semantics), which is what Phase 2's agent trigger will use.
 */
@Component
public class LiveEventStream {

    private static final Logger log = LoggerFactory.getLogger(LiveEventStream.class);
    private static final long NO_TIMEOUT = 0L;

    private final List<SseEmitter> emitters = new CopyOnWriteArrayList<>();

    public SseEmitter subscribe() {
        SseEmitter emitter = new SseEmitter(NO_TIMEOUT);
        emitters.add(emitter);
        emitter.onCompletion(() -> emitters.remove(emitter));
        emitter.onTimeout(() -> emitters.remove(emitter));
        emitter.onError(e -> emitters.remove(emitter));
        return emitter;
    }

    @KafkaListener(
            topics = "${driftwatch.events-topic:driftwatch.events}",
            groupId = "#{'driftwatch-live-' + T(java.util.UUID).randomUUID()}",
            properties = "auto.offset.reset=latest")
    public void onEvent(String eventJson) {
        for (SseEmitter emitter : emitters) {
            try {
                emitter.send(SseEmitter.event().name("timeline").data(eventJson));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(emitter); // browser tab closed
            }
        }
        log.debug("Broadcast event to {} SSE client(s)", emitters.size());
    }
}
