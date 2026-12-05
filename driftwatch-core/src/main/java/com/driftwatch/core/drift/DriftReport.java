package com.driftwatch.core.drift;

import com.driftwatch.core.drift.DriftEngine.KeyDrift;
import com.driftwatch.core.drift.DriftEngine.Severity;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/** The latest drift picture for one service. {@code id == service}, so saving replaces it. */
@Document("drift_reports")
public record DriftReport(
        @Id String id,
        String service,
        Instant computedAt,
        List<String> environments,
        List<KeyDrift> drifts,
        Map<String, Long> counts) {

    public static DriftReport of(String service, List<String> environments, List<KeyDrift> drifts) {
        // String keys (not the enum) because Mongo document field names must be strings.
        Map<String, Long> counts = drifts.stream()
                .collect(Collectors.groupingBy(d -> d.severity().name(), Collectors.counting()));
        return new DriftReport(service, service, Instant.now(), environments, drifts, counts);
    }

    /** Keys that need attention (WARN or HIGH). INFO drift is expected and excluded. */
    public Map<String, KeyDrift> actionable() {
        return drifts.stream().filter(d -> d.severity() != Severity.INFO)
                .collect(Collectors.toMap(KeyDrift::key, Function.identity()));
    }
}
