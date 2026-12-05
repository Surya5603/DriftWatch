# Design decisions (ADR log)

Short records of *why* things are built the way they are. Interviewers ask "why", not "what".

## ADR-001: Store fingerprints, never secrets
**Context:** drift detection must compare secret values (is UAT's DB password the same as SIT's?).
**Decision:** mask sensitive values at capture time and store only a salted HMAC-SHA256 fingerprint (16 hex chars).
**Why:** equality and change detection still work; a database leak exposes no secrets. Salt (HMAC key) prevents
rainbow-table lookups of weak passwords. Entropy detection catches credentials stored under innocent key names.
**Trade-off:** you can see *that* a secret differs, never *what* it is. That's intended.

## ADR-002: Snapshot only on change (content hash)
**Decision:** hash `key=fingerprint` pairs; write a new snapshot only if the hash differs from the last one.
**Why:** polling every 15–30s would otherwise create thousands of identical documents per day. The collection
becomes a change history for free.

## ADR-003: Kafka events keyed by service
**Decision:** topic `driftwatch.events`, 3 partitions, key = service name.
**Why:** per-service ordering (a CONFIG_CHANGED event never overtakes the DRIFT_DETECTED it caused) while still
scaling across services. UI consumers use a random group id (broadcast); Phase 2 agents will use a shared
group (work-queue).

## ADR-004: Known dual write (Mongo, then Kafka)
**Decision (Phase 1):** save the event to Mongo, then publish to Kafka; log publish failures.
**Risk:** a crash between the two writes loses the Kafka message (Mongo still has it).
**Planned fix (Phase 6):** transactional outbox + relay.

## ADR-005: Severity rules encode operational knowledge
MISSING = HIGH (classic "works in SIT" bug). Mismatch on expected-to-differ keys (URLs, hosts) = INFO.
Different secrets per environment = INFO (correct). **Same** secret across environments = WARN (a lower
environment holding a higher environment's credential).
