import type { DriftReport, ServiceView, TimelineEvent } from './types'

async function get<T>(path: string): Promise<T | null> {
  const res = await fetch(`/api${path}`)
  if (res.status === 404) return null
  if (!res.ok) throw new Error(`${res.status} ${res.statusText} for ${path}`)
  return res.json() as Promise<T>
}

export const api = {
  services: () => get<ServiceView[]>('/services').then((r) => r ?? []),
  drift: (service: string) => get<DriftReport>(`/services/${encodeURIComponent(service)}/drift`),
  timeline: (service?: string) =>
    get<TimelineEvent[]>(`/timeline?limit=100${service ? `&service=${encodeURIComponent(service)}` : ''}`)
      .then((r) => r ?? []),
  capture: () => fetch('/api/capture', { method: 'POST' }),
}

/** Subscribes to live timeline events (Kafka → Spring SSE → browser). Returns an unsubscribe function. */
export function subscribe(onEvent: (e: TimelineEvent) => void, onStatus: (live: boolean) => void): () => void {
  const source = new EventSource('/api/stream')
  source.onopen = () => onStatus(true)
  source.onerror = () => onStatus(false) // EventSource retries automatically
  source.addEventListener('timeline', (msg) => onEvent(JSON.parse((msg as MessageEvent).data)))
  return () => source.close()
}
