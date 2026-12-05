import { useState } from 'react'
import type { DriftReport, Severity } from '../types'
import { timeAgo } from '../format'

const KIND_LABEL = { MISSING: 'missing', VALUE_MISMATCH: 'mismatch', SHARED_SECRET: 'shared secret' } as const
const ABSENT = '<missing>'

export function DriftTable({ report }: { report: DriftReport | null }) {
  const [showInfo, setShowInfo] = useState(false)

  if (!report) {
    return (
      <div className="empty">
        <p>No drift report yet.</p>
        <p className="muted">It appears once at least two environments of this service have been captured.</p>
      </div>
    )
  }

  const rows = report.drifts.filter((d) => showInfo || d.severity !== 'INFO')
  const infoCount = report.counts.INFO ?? 0

  return (
    <div>
      <div className="table-toolbar">
        <span className="muted">
          {report.environments.join(' vs ')} · computed {timeAgo(report.computedAt)}
        </span>
        {infoCount > 0 && (
          <label className="toggle">
            <input type="checkbox" checked={showInfo} onChange={(e) => setShowInfo(e.target.checked)} />
            show {infoCount} expected difference{infoCount > 1 ? 's' : ''}
          </label>
        )}
      </div>

      {rows.length === 0 ? (
        <div className="empty">
          <p>No actionable drift 🎉</p>
          <p className="muted">All environments agree on every key that should match.</p>
        </div>
      ) : (
        <table className="drift">
          <thead>
            <tr>
              <th>Severity</th>
              <th>Key</th>
              {report.environments.map((env) => <th key={env}>{env}</th>)}
            </tr>
          </thead>
          <tbody>
            {rows.map((d) => (
              <tr key={d.key}>
                <td>
                  <SeverityPill severity={d.severity} />
                  <span className="kind">{KIND_LABEL[d.kind]}</span>
                </td>
                <td className="key">
                  {d.key}
                  {d.sensitive && <span className="lock" title="Secret: only a salted fingerprint is stored">🔒</span>}
                </td>
                {report.environments.map((env) => {
                  const v = d.valuesByEnv[env]
                  return (
                    <td key={env} className={`val ${v === ABSENT ? 'absent' : ''}`}>
                      {v === ABSENT ? 'not set' : v}
                    </td>
                  )
                })}
              </tr>
            ))}
          </tbody>
        </table>
      )}
    </div>
  )
}

function SeverityPill({ severity }: { severity: Severity }) {
  return <span className={`pill ${severity.toLowerCase()}`}>{severity}</span>
}
