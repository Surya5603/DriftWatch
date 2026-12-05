import { useCallback, useEffect, useRef, useState } from 'react'
import { api, subscribe } from './api'
import type { DriftReport, ServiceView, TimelineEvent } from './types'
import { ServiceList } from './components/ServiceList'
import { DriftTable } from './components/DriftTable'
import { Timeline } from './components/Timeline'

const REFRESH_EVENTS = new Set(['CONFIG_CHANGED', 'DRIFT_DETECTED', 'DRIFT_RESOLVED', 'SNAPSHOT_BASELINE',
  'SOURCE_UNREACHABLE', 'SOURCE_RECOVERED'])

export default function App() {
  const [services, setServices] = useState<ServiceView[]>([])
  const [selected, setSelected] = useState<string | null>(null)
  const [report, setReport] = useState<DriftReport | null>(null)
  const [events, setEvents] = useState<TimelineEvent[]>([])
  const [live, setLive] = useState(false)
  const [capturing, setCapturing] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const selectedRef = useRef<string | null>(null) // lets the long-lived SSE handler read the current selection
  selectedRef.current = selected

  const loadServices = useCallback(async () => {
    try {
      const list = await api.services()
      setServices(list)
      setSelected((cur) => cur ?? list[0]?.service ?? null)
      setError(null)
    } catch (e) {
      setError(`Cannot reach DriftWatch core: ${(e as Error).message}`)
    }
  }, [])

  const loadSelected = useCallback(async (service: string) => {
    const [r, t] = await Promise.all([api.drift(service), api.timeline(service)])
    setReport(r)
    setEvents(t)
  }, [])

  useEffect(() => { loadServices() }, [loadServices])

  useEffect(() => {
    if (selected) loadSelected(selected).catch((e) => setError((e as Error).message))
  }, [selected, loadSelected])

  // Live updates: prepend new events for the selected service and refresh drift/status when relevant.
  useEffect(() => {
    return subscribe((event) => {
      const cur = selectedRef.current
      if (event.service === cur) {
        setEvents((prev) => (prev.some((p) => p.id === event.id) ? prev : [event, ...prev].slice(0, 100)))
        if (REFRESH_EVENTS.has(event.type)) api.drift(cur).then(setReport)
      }
      if (REFRESH_EVENTS.has(event.type)) loadServices()
    }, setLive)
  }, [loadServices])

  const captureNow = async () => {
    setCapturing(true)
    try {
      await api.capture()
      await loadServices()
      if (selected) await loadSelected(selected)
    } finally {
      setCapturing(false)
    }
  }

  return (
    <div className="app">
      <header>
        <div className="brand">
          <span className="logo">◈</span> DriftWatch
          <span className="tag">config drift · change timeline</span>
        </div>
        <div className="header-actions">
          <span className={`live ${live ? 'on' : ''}`}>
            <span className="dot" /> {live ? 'live' : 'offline'}
          </span>
          <button className="primary" onClick={captureNow} disabled={capturing}>
            {capturing ? 'Capturing…' : 'Capture now'}
          </button>
        </div>
      </header>

      {error && <div className="error">{error}</div>}

      <main>
        <aside className="panel">
          <h2>Services</h2>
          <ServiceList services={services} selected={selected} onSelect={setSelected} />
        </aside>

        <section className="panel grow">
          <h2>Drift {selected && <span className="muted">· {selected}</span>}</h2>
          {selected ? <DriftTable report={report} /> : <p className="muted pad">Select a service.</p>}
        </section>

        <section className="panel timeline-panel">
          <h2>Timeline</h2>
          <Timeline events={events} />
        </section>
      </main>
    </div>
  )
}
