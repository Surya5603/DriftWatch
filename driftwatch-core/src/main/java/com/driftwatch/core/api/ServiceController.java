package com.driftwatch.core.api;

import com.driftwatch.core.config.DriftwatchProperties;
import com.driftwatch.core.config.DriftwatchProperties.Target;
import com.driftwatch.core.drift.DriftReport;
import com.driftwatch.core.drift.DriftService;
import com.driftwatch.core.snapshot.CaptureService;
import com.driftwatch.core.snapshot.ConfigSnapshot;
import com.driftwatch.core.snapshot.ConfigSnapshotRepository;
import com.driftwatch.core.snapshot.TargetStatusRegistry;
import com.driftwatch.core.snapshot.TargetStatusRegistry.TargetStatus;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/** Read API for the UI: services, their environments' health, drift and snapshot history. */
@RestController
@RequestMapping("/api")
public class ServiceController {

    public record ServiceView(String service, List<TargetStatus> environments, Map<String, Long> driftCounts) {}

    public record SnapshotSummary(String id, String environment, Instant capturedAt, int keys, String contentHash) {}

    private final DriftwatchProperties props;
    private final TargetStatusRegistry statuses;
    private final DriftService driftService;
    private final ConfigSnapshotRepository snapshots;
    private final CaptureService captureService;

    public ServiceController(DriftwatchProperties props, TargetStatusRegistry statuses, DriftService driftService,
                             ConfigSnapshotRepository snapshots, CaptureService captureService) {
        this.props = props;
        this.statuses = statuses;
        this.driftService = driftService;
        this.snapshots = snapshots;
        this.captureService = captureService;
    }

    @GetMapping("/services")
    public List<ServiceView> services() {
        Map<String, List<Target>> byService = props.targets().stream()
                .collect(Collectors.groupingBy(Target::service, TreeMap::new, Collectors.toList()));
        return byService.entrySet().stream()
                .map(e -> new ServiceView(e.getKey(), statuses.all(e.getValue()),
                        driftService.latest(e.getKey()).map(DriftReport::counts).orElse(Map.of())))
                .toList();
    }

    @GetMapping("/services/{service}/drift")
    public DriftReport drift(@PathVariable String service) {
        return driftService.latest(service)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND,
                        "No drift report yet for " + service + " (needs snapshots from 2+ environments)"));
    }

    @GetMapping("/services/{service}/snapshots")
    public List<SnapshotSummary> history(@PathVariable String service, @RequestParam String environment) {
        return snapshots.findTop20ByServiceAndEnvironmentOrderByCapturedAtDesc(service, environment).stream()
                .map(s -> new SnapshotSummary(s.id(), s.environment(), s.capturedAt(), s.entries().size(), s.contentHash()))
                .toList();
    }

    @GetMapping("/snapshots/{id}")
    public ConfigSnapshot snapshot(@PathVariable String id) {
        return snapshots.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "snapshot not found"));
    }

    /** Capture now instead of waiting for the next poll (used by the demo script and the UI button). */
    @PostMapping("/capture")
    public ResponseEntity<Map<String, Object>> captureNow() {
        captureService.captureAll();
        return ResponseEntity.ok(Map.of("captured", props.targets().size()));
    }
}
