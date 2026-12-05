package com.driftwatch.core.timeline;

/** Everything that can appear on a service's timeline. Phase 2 agents read these as evidence. */
public enum EventType {
    SNAPSHOT_BASELINE,
    CONFIG_CHANGED,
    DRIFT_DETECTED,
    DRIFT_RESOLVED,
    DEPLOYED,
    SOURCE_UNREACHABLE,
    SOURCE_RECOVERED
}
