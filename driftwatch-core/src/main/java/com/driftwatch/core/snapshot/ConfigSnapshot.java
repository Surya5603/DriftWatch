package com.driftwatch.core.snapshot;

import com.driftwatch.core.model.ConfigEntry;
import com.driftwatch.core.model.SourceType;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.CompoundIndex;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

/**
 * A point-in-time copy of one target's masked config. A new document is written only when
 * the content hash changes, so the collection is effectively a change history.
 * <p>
 * Entries are a list (not a map) because Mongo field names can't safely hold the dots in
 * property keys like {@code payments.timeout-ms}.
 */
@Document("config_snapshots")
@CompoundIndex(name = "target_time", def = "{'service': 1, 'environment': 1, 'capturedAt': -1}")
public record ConfigSnapshot(
        @Id String id,
        String service,
        String environment,
        SourceType source,
        Instant capturedAt,
        String contentHash,
        List<ConfigEntry> entries) {
}
