import type { EventType, TimelineEvent } from '../types'
import { clockTime } from '../format'

const STYLE: Record<EventType, { label: string; tone: string }> = {
  SNAPSHOT_BASELINE: { label: 'baseline', tone: 'neutral' },
  CONFIG_CHANGED: { label: 'config', tone: 'blue' },
  DRIFT_DETECTED: { label: 'drift', tone: 'red' },
  DRIFT_RESOLVED: { label: 'resolved', tone: 'green' },
  DEPLOYED: { label: 'deploy', tone: 'violet' },
  SOURCE_UNREACHABLE: { label: 'down', tone: 'red' },
  SOURCE_RECOVERED: { label: 'up', tone: 'green' },
}

interface Change { key: string; type: string; before: string | null; after: string | null }

export function Timeline({ events }: { events: TimelineEvent[] }) {
  if (events.length === 0) {
    return <p className="muted pad">No events yet. They appear as targets are captured.</p>
  }
  return (
    <ol className="timeline">
      {events.map((e) => {
        const s = STYLE[e.type]
        const changes = (e.details?.changes as Change[] | undefined) ?? []
        return (
          <li key={e.id} className="event">
            <span className={`chip ${s.tone}`}>{s.label}</span>
            <div className="event-body">
              <div className="event-head">
                <span className="event-svc">
                  {e.service}
                  {e.environment && <span className="event-env">{e.environment}</span>}
                </span>
                <time>{clockTime(e.occurredAt)}</time>
              </div>
              <div className="event-summary">{e.summary}</div>
              {changes.length > 0 && (
                <ul className="changes">
                  {changes.slice(0, 4).map((c) => (
                    <li key={c.key}>
                      <code>{c.key}</code>{' '}
                      <span className="muted">{c.before ?? '∅'} → {c.after ?? '∅'}</span>
                    </li>
                  ))}
                  {changes.length > 4 && <li className="muted">+{changes.length - 4} more</li>}
                </ul>
              )}
            </div>
          </li>
        )
      })}
    </ol>
  )
}
