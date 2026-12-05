package com.driftwatch.core.snapshot;

import com.driftwatch.core.config.DriftwatchProperties.Target;
import com.driftwatch.core.model.SourceType;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory health of every polled target. Only state <i>transitions</i> (UP to DOWN, DOWN to UP)
 * become timeline events, so a service that's down for an hour produces one event, not 120.
 */
@Component
public class TargetStatusRegistry {

    public enum State { UNKNOWN, UP, DOWN }

    public record TargetStatus(String service, String environment, SourceType source, State state,
                               Instant lastAttempt, Instant lastSuccess, String lastError) {}

    private final Map<String, TargetStatus> statuses = new ConcurrentHashMap<>();

    /** @return true if this is a recovery (previous state was DOWN). */
    public boolean markUp(Target t) {
        Instant now = Instant.now();
        TargetStatus prev = statuses.put(t.id(),
                new TargetStatus(t.service(), t.environment(), t.source(), State.UP, now, now, null));
        return prev != null && prev.state() == State.DOWN;
    }

    /** @return true if this is a new outage (previous state was not DOWN). */
    public boolean markDown(Target t, String error) {
        TargetStatus prev = statuses.get(t.id());
        Instant lastSuccess = prev == null ? null : prev.lastSuccess();
        statuses.put(t.id(), new TargetStatus(t.service(), t.environment(), t.source(), State.DOWN,
                Instant.now(), lastSuccess, error));
        return prev == null || prev.state() != State.DOWN;
    }

    public TargetStatus get(Target t) {
        return statuses.getOrDefault(t.id(),
                new TargetStatus(t.service(), t.environment(), t.source(), State.UNKNOWN, null, null, null));
    }

    public List<TargetStatus> all(Collection<Target> targets) {
        return targets.stream().map(this::get)
                .sorted(Comparator.comparing(TargetStatus::service).thenComparing(TargetStatus::environment))
                .toList();
    }
}
