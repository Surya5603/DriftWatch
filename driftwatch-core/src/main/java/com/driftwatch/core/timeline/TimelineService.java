package com.driftwatch.core.timeline;

import com.driftwatch.core.config.DriftwatchProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

import java.util.List;
import java.util.Map;

/**
 * Records timeline events: saves them to Mongo, then publishes them to Kafka.
 *
 * <h2>Known trade-off: dual write</h2>
 * Saving to Mongo and then publishing to Kafka is two separate writes. If the process dies between
 * them, the event is in Mongo but never reaches Kafka. That's acceptable for Phase 1 (the UI also
 * reads Mongo). In the hardening phase this becomes a <b>transactional outbox</b>: write the event
 * and an outbox row together, and let a relay publish the outbox to Kafka. Expect this interview question.
 */
@Service
public class TimelineService {

    private static final Logger log = LoggerFactory.getLogger(TimelineService.class);

    private final TimelineEventRepository repository;
    private final KafkaTemplate<String, String> kafka;
    private final JsonMapper json;
    private final String topic;

    public TimelineService(TimelineEventRepository repository, KafkaTemplate<String, String> kafka,
                           JsonMapper json, DriftwatchProperties props) {
        this.repository = repository;
        this.kafka = kafka;
        this.json = json;
        this.topic = props.eventsTopic();
    }

    public TimelineEvent record(EventType type, String service, String environment,
                                String summary, Map<String, Object> details) {
        TimelineEvent event = repository.save(TimelineEvent.of(type, service, environment, summary, details));
        try {
            // Key = service, so all events of one service land on one partition, in order.
            kafka.send(topic, service, json.writeValueAsString(event))
                    .whenComplete((result, ex) -> {
                        if (ex != null) {
                            log.warn("Kafka publish failed for event {} ({}): {}", event.id(), type, ex.getMessage());
                        }
                    });
        } catch (RuntimeException e) {
            log.warn("Could not publish event {} to Kafka: {}", event.id(), e.getMessage());
        }
        log.info("[{}] {} {}: {}", type, service, environment == null ? "" : environment, summary);
        return event;
    }

    public List<TimelineEvent> recent(String service, int limit) {
        var page = PageRequest.of(0, Math.clamp(limit, 1, 500));
        return service == null || service.isBlank()
                ? repository.findAllByOrderByOccurredAtDesc(page)
                : repository.findByServiceOrderByOccurredAtDesc(service, page);
    }
}
