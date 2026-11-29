// UC-07 Reschedule / Adjourn Hearing (clerk). Pick a hearing from the list, then move it or adjourn it.
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { hearingsApi } from '../../api/client'
import type { Hearing, HearingStatus } from '../../api/types'
import { ErrorBox, SuccessBox } from '../../components/Feedback'
import { fmtDateTime } from '../../lib/format'
import { HearingBadge } from './HearingBadge'
import { SlotPicker } from './SlotPicker'

type Filter = 'OPEN' | 'ALL' | HearingStatus

function ActionPanel({ hearing, onDone, onCancel }: { hearing: Hearing; onDone: (msg: string) => void; onCancel: () => void }) {
  const canAdjourn = hearing.status === 'SCHEDULED'
  const [mode, setMode] = useState<'reschedule' | 'adjourn'>('reschedule')
  const [slot, setSlot] = useState<string | null>(null)
  const [reason, setReason] = useState('')
  const [busy, setBusy] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)

  async function submit() {
    setApiError(null)
    if (!reason.trim()) { setFormError('Enter a reason.'); return }
    if (mode === 'reschedule' && !slot) { setFormError('Show the free slots and pick a new one.'); return }
    setFormError(null)
    setBusy(true)
    try {
      if (mode === 'reschedule' && slot) {
        const h = await hearingsApi.reschedule(hearing.id, { newDateTime: slot, reason: reason.trim() })
        onDone(`Hearing ${h.hearingNumber} moved to ${fmtDateTime(h.scheduledAt)}.`)
      } else {
        const h = await hearingsApi.adjourn(hearing.id, { reason: reason.trim() })
        onDone(`Hearing ${h.hearingNumber} is adjourned without a new date. Reschedule it when a date is fixed.`)
      }
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <div className="subpanel">
      <h2>{hearing.hearingNumber} — {hearing.caseNumber}</h2>
      <p className="muted">Currently {hearing.status.toLowerCase()}, {fmtDateTime(hearing.scheduledAt)}.</p>
      <div className="actions">
        <button type="button" className={mode === 'reschedule' ? '' : 'btn-secondary'} onClick={() => setMode('reschedule')}>
          Reschedule
        </button>
        {canAdjourn && (
          <button type="button" className={mode === 'adjourn' ? '' : 'btn-secondary'} onClick={() => setMode('adjourn')}>
            Adjourn
          </button>
        )}
      </div>
      {!canAdjourn && <p className="muted">Only a scheduled hearing can be adjourned.</p>}

      {mode === 'reschedule' && <SlotPicker caseId={hearing.caseId} value={slot} onChange={setSlot} />}
      <label>
        Reason
        <input value={reason} maxLength={300} onChange={(e) => setReason(e.target.value)} />
      </label>
      {formError && <p className="error" role="alert">{formError}</p>}
      <ErrorBox error={apiError} />
      <div className="actions">
        <button type="button" disabled={busy} onClick={() => void submit()}>
          {busy ? 'Saving…' : mode === 'reschedule' ? 'Save new date' : 'Adjourn hearing'}
        </button>
        <button type="button" className="btn-secondary" onClick={onCancel}>Cancel</button>
      </div>
    </div>
  )
}

export function ManageHearingsPage() {
  const [filter, setFilter] = useState<Filter>('OPEN')
  const [items, setItems] = useState<Hearing[] | null>(null)
  const [loadError, setLoadError] = useState<unknown>(null)
  const [selected, setSelected] = useState<Hearing | null>(null)
  const [message, setMessage] = useState<string | null>(null)

  const load = useCallback(async () => {
    setLoadError(null)
    try {
      const all = await hearingsApi.list(filter === 'OPEN' || filter === 'ALL' ? undefined : { status: filter })
      setItems(filter === 'OPEN' ? all.filter((h) => h.status !== 'COMPLETED') : all)
    } catch (err) {
      setItems(null)
      setLoadError(err)
    }
  }, [filter])

  useEffect(() => { setSelected(null); void load() }, [load])

  return (
    <section className="panel">
      <h1>Reschedule / Adjourn Hearing</h1>
      <p className="muted">UC-07: move a hearing to another free slot, or adjourn it when no new date is fixed yet.</p>
      <label>
        Show
        <select value={filter} onChange={(e) => setFilter(e.target.value as Filter)}>
          <option value="OPEN">Open hearings (not completed)</option>
          <option value="PENDING">Pending approval</option>
          <option value="SCHEDULED">Scheduled</option>
          <option value="ADJOURNED">Adjourned</option>
          <option value="COMPLETED">Completed</option>
          <option value="ALL">All</option>
        </select>
      </label>
      <ErrorBox error={loadError} />
      {message && <SuccessBox>{message}</SuccessBox>}
      {!items && !loadError && <p className="muted">Loading…</p>}
      {items && items.length === 0 && <p className="muted">No hearings found.</p>}
      {items && items.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Hearing</th><th>Case</th><th>Judge</th><th>Date and time</th><th>Status</th><th></th></tr>
            </thead>
            <tbody>
              {items.map((h) => (
                <tr key={h.id}>
                  <td>{h.hearingNumber}</td>
                  <td><Link to={`/cases/${h.caseId}`}>{h.caseNumber}</Link><div className="muted">{h.caseTitle}</div></td>
                  <td>{h.judge ?? '-'}</td>
                  <td>{h.scheduledAt ? fmtDateTime(h.scheduledAt) : 'No date yet'}</td>
                  <td><HearingBadge status={h.status} /></td>
                  <td>
                    {h.status !== 'COMPLETED' && (
                      <button type="button" className="btn-secondary" onClick={() => { setSelected(h); setMessage(null) }}>
                        Change
                      </button>
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {selected && (
        <ActionPanel
          key={selected.id}
          hearing={selected}
          onCancel={() => setSelected(null)}
          onDone={(msg) => { setSelected(null); setMessage(msg); void load() }}
        />
      )}
    </section>
  )
}
