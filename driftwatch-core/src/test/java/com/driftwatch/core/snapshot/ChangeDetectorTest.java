package com.driftwatch.core.snapshot;

import com.driftwatch.core.guard.SecretMasker;
import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.RawValue;
import com.driftwatch.core.snapshot.ChangeDetector.ChangeType;
import com.driftwatch.core.snapshot.ChangeDetector.ConfigChange;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ChangeDetectorTest {

    private final SecretMasker masker = new SecretMasker(List.of("*password*"), "salt", 4.0, 20);

    private ConfigEntry e(String key, String value) {
        return masker.mask(key, RawValue.plain(value));
    }

    @Test
    void detectsAddedRemovedAndModified() {
        var before = List.of(e("a", "1"), e("b", "2"), e("c", "3"));
        var after = List.of(e("a", "1"), e("b", "20"), e("d", "4"));

        List<ConfigChange> changes = ChangeDetector.diff(before, after);

        assertThat(changes).extracting(ConfigChange::key, ConfigChange::type).containsExactly(
                org.assertj.core.groups.Tuple.tuple("b", ChangeType.MODIFIED),
                org.assertj.core.groups.Tuple.tuple("c", ChangeType.REMOVED),
                org.assertj.core.groups.Tuple.tuple("d", ChangeType.ADDED));
    }

    @Test
    void secretChangeIsDetectedWithoutRevealingValue() {
        var changes = ChangeDetector.diff(List.of(e("db.password", "old-secret")), List.of(e("db.password", "new-secret")));
        assertThat(changes).hasSize(1);
        assertThat(changes.getFirst().sensitive()).isTrue();
        assertThat(changes.toString()).doesNotContain("old-secret").doesNotContain("new-secret");
    }

    @Test
    void contentHashIgnoresOrder() {
        var entries = List.of(e("a", "1"), e("b", "2"));
        var reversed = new ArrayList<>(entries).reversed();
        assertThat(ChangeDetector.contentHash(entries)).isEqualTo(ChangeDetector.contentHash(reversed));
        assertThat(ChangeDetector.contentHash(entries)).isNotEqualTo(ChangeDetector.contentHash(List.of(e("a", "1"))));
    }
}
