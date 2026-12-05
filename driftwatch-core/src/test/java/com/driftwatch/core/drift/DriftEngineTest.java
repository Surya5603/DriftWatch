package com.driftwatch.core.drift;

import com.driftwatch.core.drift.DriftEngine.DriftKind;
import com.driftwatch.core.drift.DriftEngine.KeyDrift;
import com.driftwatch.core.drift.DriftEngine.Severity;
import com.driftwatch.core.guard.SecretMasker;
import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.RawValue;
import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class DriftEngineTest {

    private final SecretMasker masker = new SecretMasker(List.of("*password*", "*token*"), "salt", 4.0, 20);
    private final DriftEngine engine = new DriftEngine(List.of("*.url"), List.of("spring.application.name"));

    private ConfigEntry e(String key, String value) {
        return masker.mask(key, RawValue.plain(value));
    }

    private KeyDrift find(List<KeyDrift> drifts, String key) {
        return drifts.stream().filter(d -> d.key().equals(key)).findFirst().orElse(null);
    }

    @Test
    void detectsAllDriftKindsWithCorrectSeverity() {
        Map<String, List<ConfigEntry>> envs = new LinkedHashMap<>();
        envs.put("sit", List.of(e("db.url", "jdbc://sit"), e("payments.timeout-ms", "3000"),
                e("feature.x", "true"), e("db.password", "same"), e("api.token", "t1"),
                e("spring.application.name", "a"), e("checkin.window-hours", "48")));
        envs.put("uat", List.of(e("db.url", "jdbc://uat"), e("payments.timeout-ms", "1500"),
                e("db.password", "same"), e("api.token", "t2"),
                e("spring.application.name", "b"), e("checkin.window-hours", "48")));

        List<KeyDrift> drifts = engine.compare(envs);

        assertThat(find(drifts, "feature.x").kind()).isEqualTo(DriftKind.MISSING);
        assertThat(find(drifts, "feature.x").severity()).isEqualTo(Severity.HIGH);
        assertThat(find(drifts, "feature.x").valuesByEnv()).containsEntry("uat", DriftEngine.ABSENT);

        assertThat(find(drifts, "payments.timeout-ms").severity()).isEqualTo(Severity.WARN);
        assertThat(find(drifts, "db.url").severity()).isEqualTo(Severity.INFO);          // expected to differ
        assertThat(find(drifts, "api.token").severity()).isEqualTo(Severity.INFO);       // secrets should differ
        assertThat(find(drifts, "db.password").kind()).isEqualTo(DriftKind.SHARED_SECRET);

        assertThat(find(drifts, "spring.application.name")).isNull();                   // ignored
        assertThat(find(drifts, "checkin.window-hours")).isNull();                      // identical

        assertThat(drifts.getFirst().severity()).isEqualTo(Severity.HIGH);              // sorted by severity
    }

    @Test
    void secretValuesNeverAppearInReport() {
        var drifts = engine.compare(Map.of(
                "sit", List.of(e("db.password", "sit-pass-123")),
                "uat", List.of(e("db.password", "uat-pass-456"))));
        assertThat(drifts.toString()).doesNotContain("sit-pass-123").doesNotContain("uat-pass-456");
    }

    @Test
    void needsAtLeastTwoEnvironments() {
        assertThat(engine.compare(Map.of("sit", List.of(e("a", "1"))))).isEmpty();
    }
}
