import type { ServiceView } from '../types'
import { timeAgo } from '../format'

interface Props {
  services: ServiceView[]
  selected: string | null
  onSelect: (service: string) => void
}

export function ServiceList({ services, selected, onSelect }: Props) {
  if (services.length === 0) {
    return <p className="muted pad">No targets configured.</p>
  }
  return (
    <ul className="service-list">
      {services.map((s) => {
        const high = s.driftCounts.HIGH ?? 0
        const warn = s.driftCounts.WARN ?? 0
        return (
          <li key={s.service}>
            <button
              className={`service ${selected === s.service ? 'active' : ''}`}
              onClick={() => onSelect(s.service)}
            >
              <div className="service-head">
                <span className="service-name">{s.service}</span>
                <span className="badges">
                  {high > 0 && <span className="badge high">{high}</span>}
                  {warn > 0 && <span className="badge warn">{warn}</span>}
                  {high + warn === 0 && <span className="badge ok">clean</span>}
                </span>
              </div>
              <div className="envs">
                {s.environments.map((e) => (
                  <span
                    key={e.environment}
                    className="env"
                    title={e.lastError ?? `${e.source} · last success ${timeAgo(e.lastSuccess)}`}
                  >
                    <span className={`dot ${e.state.toLowerCase()}`} />
                    {e.environment}
                    <span className="src">{e.source === 'SSM' ? 'ssm' : 'actuator'}</span>
                  </span>
                ))}
              </div>
            </button>
          </li>
        )
      })}
    </ul>
  )
}
