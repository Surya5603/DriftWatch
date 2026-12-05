package com.driftwatch.core.timeline;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * One event on the timeline: a config change, drift, deployment or source outage.
 * Stored in Mongo AND published to Kafka (topic {@code driftwatch.events}).
 */
@Document("timeline_events")
@CompoundIndex(name = "service_time", def = "{'service': 1, 'occurredAt': -1}")
public record TimelineEvent(
        @Id String id,
        EventType type,
        String service,
        String environment,
        Instant occurredAt,
        String summary,
        Map<String, Object> details) {

    public static TimelineEvent of(EventType type, String service, String environment,
                                   String summary, Map<String, Object> details) {
        return new TimelineEvent(UUID.randomUUID().toString(), type, service, environment,
                Instant.now(), summary, details == null ? Map.of() : details);
    }
}
