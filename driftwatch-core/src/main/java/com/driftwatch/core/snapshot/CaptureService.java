package com.driftwatch.core.snapshot;

import com.driftwatch.core.config.DriftwatchProperties;
import com.driftwatch.core.config.DriftwatchProperties.Target;
import com.driftwatch.core.drift.DriftService;
import com.driftwatch.core.guard.SecretMasker;
import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.RawValue;
import com.driftwatch.core.model.SourceType;
import com.driftwatch.core.snapshot.ChangeDetector.ConfigChange;
import com.driftwatch.core.source.ConfigSource;
import com.driftwatch.core.source.SourceUnavailableException;
import com.driftwatch.core.timeline.EventType;
import com.driftwatch.core.timeline.TimelineService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * The capture pipeline for one target:
 * <pre>
 *   fetch (Actuator / SSM) → mask secrets → hash → unchanged? stop
 *                                                → changed?   save snapshot → diff vs previous
 *                                                             → CONFIG_CHANGED event → recompute drift
 * </pre>
 */
@Service
public class CaptureService {

    private static final Logger log = LoggerFactory.getLogger(CaptureService.class);
    private static final int MAX_CHANGES_IN_EVENT = 50;

    private final DriftwatchProperties props;
    private final Map<SourceType, ConfigSource> sources;
    private final SecretMasker masker;
    private final ConfigSnapshotRepository snapshots;
    private final TargetStatusRegistry statuses;
    private final TimelineService timeline;
    private final DriftService driftService;

    public CaptureService(DriftwatchProperties props, List<ConfigSource> sourceList, SecretMasker masker,
                          ConfigSnapshotRepository snapshots, TargetStatusRegistry statuses,
                          TimelineService timeline, DriftService driftService) {
        this.props = props;
        this.sources = sourceList.stream().collect(Collectors.toMap(ConfigSource::type, Function.identity(),
                (a, b) -> a, () -> new EnumMap<>(SourceType.class)));
        this.masker = masker;
        this.snapshots = snapshots;
        this.statuses = statuses;
        this.timeline = timeline;
        this.driftService = driftService;
    }

    /** Captures every configured target, then recomputes drift once per affected service. */
    public void captureAll() {
        Set<String> changedServices = new LinkedHashSet<>();
        for (Target target : props.targets()) {
            try {
                if (capture(target)) {
                    changedServices.add(target.service());
                }
            } catch (RuntimeException e) {
                // One broken target must never stop the others from being captured.
                log.error("Unexpected error capturing {}", target.id(), e);
            }
        }
        changedServices.forEach(driftService::recompute);
    }

    /** @return true if a new snapshot was stored (the content changed). */
    public boolean capture(Target target) {
        ConfigSource source = sources.get(target.source());
        if (source == null) {
            throw new IllegalStateException("No ConfigSource for " + target.source());
        }

        Map<String, RawValue> raw;
        try {
            raw = source.fetch(target);
        } catch (SourceUnavailableException e) {
            String reason = rootMessage(e);
            if (statuses.markDown(target, reason)) {
                timeline.record(EventType.SOURCE_UNREACHABLE, target.service(), target.environment(),
                        target.source() + " source unreachable", Map.of("error", reason));
            }
            return false;
        }
        if (statuses.markUp(target)) {
            timeline.record(EventType.SOURCE_RECOVERED, target.service(), target.environment(),
                    target.source() + " source reachable again", Map.of());
        }

        // Raw values go out of scope right here: only masked entries continue.
        List<ConfigEntry> entries = raw.entrySet().stream()
                .map(e -> masker.mask(e.getKey(), e.getValue()))
                .toList();
        String hash = ChangeDetector.contentHash(entries);

        Optional<ConfigSnapshot> previous =
                snapshots.findFirstByServiceAndEnvironmentOrderByCapturedAtDesc(target.service(), target.environment());
        if (previous.isPresent() && previous.get().contentHash().equals(hash)) {
            return false; // nothing changed since the last capture
        }

        snapshots.save(new ConfigSnapshot(UUID.randomUUID().toString(), target.service(), target.environment(),
                target.source(), Instant.now(), hash, entries));

        if (previous.isEmpty()) {
            timeline.record(EventType.SNAPSHOT_BASELINE, target.service(), target.environment(),
                    "Baseline captured (" + entries.size() + " keys)", Map.of("keys", entries.size()));
        } else {
            List<ConfigChange> changes = ChangeDetector.diff(previous.get().entries(), entries);
            timeline.record(EventType.CONFIG_CHANGED, target.service(), target.environment(),
                    summarize(changes), Map.of("changes", toDetails(changes)));
        }
        return true;
    }

    private static String summarize(List<ConfigChange> changes) {
        if (changes.size() == 1) {
            ConfigChange c = changes.getFirst();
            return c.type() + " " + c.key();
        }
        return changes.size() + " keys changed";
    }

    private static List<Map<String, Object>> toDetails(List<ConfigChange> changes) {
        return changes.stream().limit(MAX_CHANGES_IN_EVENT).map(c -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("key", c.key());
            m.put("type", c.type().name());
            m.put("before", c.before());
            m.put("after", c.after());
            m.put("sensitive", c.sensitive());
            return m;
        }).toList();
    }

    private static String rootMessage(Throwable e) {
        Throwable t = e;
        while (t.getCause() != null) {
            t = t.getCause();
        }
        return e.getMessage() + (t != e ? " (" + t.getClass().getSimpleName() + ": " + t.getMessage() + ")" : "");
    }
}
