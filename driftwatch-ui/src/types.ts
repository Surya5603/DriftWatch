export type State = 'UNKNOWN' | 'UP' | 'DOWN'
export type Severity = 'INFO' | 'WARN' | 'HIGH'
export type DriftKind = 'MISSING' | 'VALUE_MISMATCH' | 'SHARED_SECRET'

export interface TargetStatus {
  service: string
  environment: string
  source: 'ACTUATOR' | 'SSM'
  state: State
  lastAttempt: string | null
  lastSuccess: string | null
  lastError: string | null
}

export interface ServiceView {
  service: string
  environments: TargetStatus[]
  driftCounts: Partial<Record<Severity, number>>
}

export interface KeyDrift {
  key: string
  kind: DriftKind
  severity: Severity
  valuesByEnv: Record<string, string>
  sensitive: boolean
}

export interface DriftReport {
  service: string
  computedAt: string
  environments: string[]
  drifts: KeyDrift[]
  counts: Partial<Record<Severity, number>>
}

export type EventType =
  | 'SNAPSHOT_BASELINE' | 'CONFIG_CHANGED' | 'DRIFT_DETECTED' | 'DRIFT_RESOLVED'
  | 'DEPLOYED' | 'SOURCE_UNREACHABLE' | 'SOURCE_RECOVERED'

export interface TimelineEvent {
  id: string
  type: EventType
  service: string
  environment: string | null
  occurredAt: string
  summary: string
  details: Record<string, unknown>
}
