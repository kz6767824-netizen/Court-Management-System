// Shows the judge's free slots for a case between two dates and lets the clerk pick one (UC-06, UC-07).
import { useEffect, useState } from 'react'
import { hearingsApi } from '../../api/client'
import { ErrorBox } from '../../components/Feedback'
import { fmtDate, todayIso } from '../../lib/format'

function addDays(iso: string, n: number): string {
  const d = new Date(`${iso}T00:00:00`)
  d.setDate(d.getDate() + n)
  const pad = (x: number) => String(x).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

interface Props {
  caseId: number | null
  value: string | null
  onChange: (slot: string | null) => void
  /** change this number to reload the slots (for example after a successful save) */
  refreshKey?: number
}

export function SlotPicker({ caseId, value, onChange, refreshKey = 0 }: Props) {
  const [from, setFrom] = useState(addDays(todayIso(), 1))
  const [to, setTo] = useState(addDays(todayIso(), 14))
  const [slots, setSlots] = useState<string[] | null>(null)
  const [error, setError] = useState<unknown>(null)
  const [loading, setLoading] = useState(false)

  async function load() {
    if (caseId === null) return
    setError(null)
    setLoading(true)
    try {
      setSlots(await hearingsApi.availableSlots(caseId, from, to))
    } catch (err) {
      setSlots(null)
      setError(err)
    } finally {
      setLoading(false)
    }
  }

  useEffect(() => {
    setSlots(null)
    setError(null)
    onChange(null)
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [caseId])

  useEffect(() => {
    if (refreshKey > 0 && caseId !== null) void load()
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [refreshKey])

  const byDay: Record<string, string[]> = {}
  for (const s of slots ?? []) {
    const day = s.slice(0, 10)
    byDay[day] = [...(byDay[day] ?? []), s]
  }

  return (
    <div>
      <div className="grid-3">
        <label>From<input type="date" value={from} onChange={(e) => setFrom(e.target.value)} /></label>
        <label>To<input type="date" value={to} onChange={(e) => setTo(e.target.value)} /></label>
        <div className="row-left" style={{ alignSelf: 'end' }}>
          <button type="button" className="btn-secondary" disabled={caseId === null || loading} onClick={() => void load()}>
            {loading ? 'Loading…' : 'Show free slots'}
          </button>
        </div>
      </div>
      <ErrorBox error={error} />
      {slots && slots.length === 0 && <p className="muted">No free slots in this period. Try other dates.</p>}
      {Object.keys(byDay).sort().map((day) => (
        <div key={day}>
          <div className="slot-day">{fmtDate(day)}</div>
          <div className="slot-grid">
            {byDay[day].map((s) => (
              <button
                key={s}
                type="button"
                className={`slot-btn${value === s ? ' selected' : ''}`}
                onClick={() => onChange(value === s ? null : s)}
              >
                {s.slice(11, 16)}
              </button>
            ))}
          </div>
        </div>
      ))}
    </div>
  )
}
