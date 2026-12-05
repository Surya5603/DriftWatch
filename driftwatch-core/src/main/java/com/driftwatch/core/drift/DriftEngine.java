package com.driftwatch.core.drift;

import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.KeyPattern;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * Compares the latest snapshot of ONE service across its environments (SIT vs UAT vs PROD).
 * Pure logic, no Spring, so it is fully unit-testable.
 *
 * <h2>Rules</h2>
 * <ul>
 *   <li><b>MISSING</b> (HIGH): the key exists in some environments but not others. This is the
 *       classic "works in SIT, breaks in UAT" cause.</li>
 *   <li><b>VALUE_MISMATCH</b>: same key, different value. WARN by default; INFO when the key is
 *       expected to differ per environment (URLs, hosts, ports) or is a secret (secrets
 *       <i>should</i> differ per environment).</li>
 *   <li><b>SHARED_SECRET</b> (WARN): a secret with the same fingerprint in two or more
 *       environments, which means a lower environment holds a higher environment's credential.</li>
 * </ul>
 */
public class DriftEngine {

    public enum DriftKind { MISSING, VALUE_MISMATCH, SHARED_SECRET }

    public enum Severity { INFO, WARN, HIGH }

    public static final String ABSENT = "<missing>";

    /** One drifting key. {@code valuesByEnv} holds display-safe labels only. */
    public record KeyDrift(String key, DriftKind kind, Severity severity,
                           Map<String, String> valuesByEnv, boolean sensitive) {}

    private final List<KeyPattern> expectedToDiffer;
    private final List<KeyPattern> ignored;

    public DriftEngine(List<String> expectedToDifferPatterns, List<String> ignoredPatterns) {
        this.expectedToDiffer = KeyPattern.all(expectedToDifferPatterns);
        this.ignored = KeyPattern.all(ignoredPatterns);
    }

    /**
     * @param entriesByEnv environment name to that environment's latest masked entries.
     *                     Needs at least two environments to compare.
     */
    public List<KeyDrift> compare(Map<String, List<ConfigEntry>> entriesByEnv) {
        if (entriesByEnv.size() < 2) {
            return List.of();
        }
        // env -> (key -> entry)
        Map<String, Map<String, ConfigEntry>> byEnv = new TreeMap<>();
        Set<String> allKeys = new TreeSet<>();
        entriesByEnv.forEach((env, entries) -> {
            Map<String, ConfigEntry> m = new LinkedHashMap<>();
            entries.forEach(e -> m.put(e.key(), e));
            byEnv.put(env, m);
            allKeys.addAll(m.keySet());
        });

        List<KeyDrift> drifts = new ArrayList<>();
        for (String key : allKeys) {
            if (KeyPattern.anyMatch(ignored, key)) {
                continue;
            }
            Map<String, String> labels = new TreeMap<>();
            Set<String> fingerprints = new HashSet<>();
            boolean missingSomewhere = false;
            boolean sensitive = false;
            for (var env : byEnv.entrySet()) {
                ConfigEntry e = env.getValue().get(key);
                if (e == null) {
                    missingSomewhere = true;
                    labels.put(env.getKey(), ABSENT);
                } else {
                    sensitive |= e.sensitive();
                    fingerprints.add(e.fingerprint());
                    labels.put(env.getKey(), e.label());
                }
            }
            boolean expected = KeyPattern.anyMatch(expectedToDiffer, key);

            if (missingSomewhere) {
                drifts.add(new KeyDrift(key, DriftKind.MISSING, expected ? Severity.WARN : Severity.HIGH,
                        labels, sensitive));
            } else if (fingerprints.size() > 1) {
                Severity severity = (expected || sensitive) ? Severity.INFO : Severity.WARN;
                drifts.add(new KeyDrift(key, DriftKind.VALUE_MISMATCH, severity, labels, sensitive));
            } else if (sensitive) {
                // Present everywhere with ONE fingerprint: the same secret is reused across environments.
                drifts.add(new KeyDrift(key, DriftKind.SHARED_SECRET, Severity.WARN, labels, true));
            }
        }
        drifts.sort(Comparator.comparing(KeyDrift::severity).reversed().thenComparing(KeyDrift::key));
        return drifts;
    }
}
