package com.driftwatch.core.snapshot;

import com.driftwatch.core.model.ConfigEntry;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Compares two snapshots of the same service and environment over time. Pure logic. */
public final class ChangeDetector {

    public enum ChangeType { ADDED, REMOVED, MODIFIED }

    /** A display-safe description of one changed key (never contains raw secrets). */
    public record ConfigChange(String key, ChangeType type, String before, String after, boolean sensitive) {}

    private ChangeDetector() {}

    public static List<ConfigChange> diff(Collection<ConfigEntry> before, Collection<ConfigEntry> after) {
        Map<String, ConfigEntry> old = index(before);
        Map<String, ConfigEntry> now = index(after);
        TreeSet<String> keys = new TreeSet<>(old.keySet());
        keys.addAll(now.keySet());

        List<ConfigChange> changes = new ArrayList<>();
        for (String key : keys) {
            ConfigEntry o = old.get(key);
            ConfigEntry n = now.get(key);
            if (o == null) {
                changes.add(new ConfigChange(key, ChangeType.ADDED, null, n.label(), n.sensitive()));
            } else if (n == null) {
                changes.add(new ConfigChange(key, ChangeType.REMOVED, o.label(), null, o.sensitive()));
            } else if (!o.fingerprint().equals(n.fingerprint())) {
                changes.add(new ConfigChange(key, ChangeType.MODIFIED, o.label(), n.label(),
                        o.sensitive() || n.sensitive()));
            }
        }
        return changes;
    }

    /**
     * Order-independent hash of a snapshot's content. If it matches the previous snapshot,
     * nothing changed and we skip writing a new document (keeps Mongo small).
     */
    public static String contentHash(Collection<ConfigEntry> entries) {
        String canonical = index(entries).values().stream()
                .map(e -> e.key() + "=" + e.fingerprint())
                .collect(Collectors.joining("\n"));
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Map<String, ConfigEntry> index(Collection<ConfigEntry> entries) {
        return entries.stream().collect(Collectors.toMap(ConfigEntry::key, Function.identity(),
                (a, b) -> b, TreeMap::new));
    }
}
