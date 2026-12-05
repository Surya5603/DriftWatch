package com.driftwatch.core.drift;

import com.driftwatch.core.config.DriftwatchProperties;
import com.driftwatch.core.drift.DriftEngine.KeyDrift;
import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.snapshot.ConfigSnapshotRepository;
import com.driftwatch.core.timeline.EventType;
import com.driftwatch.core.timeline.TimelineService;
import org.springframework.stereotype.Service;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * Recomputes a service's drift report after any of its environments changed, and emits
 * DRIFT_DETECTED / DRIFT_RESOLVED only for keys whose status actually changed.
 */
@Service
public class DriftService {

    private final DriftwatchProperties props;
    private final ConfigSnapshotRepository snapshots;
    private final DriftReportRepository reports;
    private final DriftEngine engine;
    private final TimelineService timeline;

    public DriftService(DriftwatchProperties props, ConfigSnapshotRepository snapshots,
                        DriftReportRepository reports, DriftEngine engine, TimelineService timeline) {
        this.props = props;
        this.snapshots = snapshots;
        this.reports = reports;
        this.engine = engine;
        this.timeline = timeline;
    }

    public Optional<DriftReport> recompute(String service) {
        Map<String, List<ConfigEntry>> latestByEnv = new LinkedHashMap<>();
        props.targets().stream()
                .filter(t -> t.service().equals(service))
                .forEach(t -> snapshots.findFirstByServiceAndEnvironmentOrderByCapturedAtDesc(service, t.environment())
                        .ifPresent(s -> latestByEnv.put(t.environment(), s.entries())));
        if (latestByEnv.size() < 2) {
            return Optional.empty(); // need at least two environments to compare
        }

        List<KeyDrift> drifts = engine.compare(latestByEnv);
        DriftReport report = DriftReport.of(service, List.copyOf(latestByEnv.keySet()), drifts);
        Map<String, KeyDrift> before = reports.findById(service).map(DriftReport::actionable).orElse(Map.of());
        Map<String, KeyDrift> after = report.actionable();
        reports.save(report);

        Set<String> appeared = new TreeSet<>(after.keySet());
        appeared.removeAll(before.keySet());
        Set<String> resolved = new TreeSet<>(before.keySet());
        resolved.removeAll(after.keySet());

        if (!appeared.isEmpty()) {
            List<KeyDrift> items = appeared.stream().map(after::get).toList();
            timeline.record(EventType.DRIFT_DETECTED, service, null,
                    appeared.size() + " drifting key(s): " + String.join(", ", limit(appeared)),
                    Map.of("drifts", items));
        }
        if (!resolved.isEmpty()) {
            timeline.record(EventType.DRIFT_RESOLVED, service, null,
                    "Drift resolved: " + String.join(", ", limit(resolved)),
                    Map.of("keys", List.copyOf(resolved)));
        }
        return Optional.of(report);
    }

    public Optional<DriftReport> latest(String service) {
        return reports.findById(service);
    }

    private static List<String> limit(Set<String> keys) {
        return keys.stream().limit(5).toList();
    }
}
