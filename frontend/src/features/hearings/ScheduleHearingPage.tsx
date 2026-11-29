// UC-06 Schedule Hearing (clerk): pick a case, pick one of the judge's free slots, propose. The judge approves later.
import { useEffect, useState } from 'react'
import { casesApi, hearingsApi } from '../../api/client'
import type { CaseSummary } from '../../api/types'
import { ErrorBox, SuccessBox } from '../../components/Feedback'
import { fmtDateTime } from '../../lib/format'
import { SlotPicker } from './SlotPicker'

export function ScheduleHearingPage() {
  const [cases, setCases] = useState<CaseSummary[]>([])
  const [loadError, setLoadError] = useState<unknown>(null)
  const [caseId, setCaseId] = useState('')
  const [slot, setSlot] = useState<string | null>(null)
  const [venue, setVenue] = useState('')
  const [busy, setBusy] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [message, setMessage] = useState<string | null>(null)
  const [refreshKey, setRefreshKey] = useState(0)

  useEffect(() => {
    casesApi.search()
      .then((all) => setCases(all.filter((c) => c.status !== 'DISPOSED' && c.status !== 'CLOSED')))
      .catch(setLoadError)
  }, [])

  async function submit() {
    setApiError(null); setMessage(null)
    if (!caseId) { setFormError('Select a case.'); return }
    if (!slot) { setFormError('Show the free slots and pick one.'); return }
    setFormError(null)
    setBusy(true)
    try {
      const h = await hearingsApi.propose({ caseId: Number(caseId), scheduledAt: slot, venue: venue.trim() || undefined })
      setMessage(`Hearing ${h.hearingNumber} proposed for ${fmtDateTime(h.scheduledAt)}. It is waiting for the judge's approval.`)
      setSlot(null)
      setRefreshKey((k) => k + 1)
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="panel">
      <h1>Schedule Hearing</h1>
      <p className="muted">UC-06: the hearing is booked with the case's judge. It stays pending until the judge approves it.</p>
      <ErrorBox error={loadError} />
      <label>
        Case
        <select value={caseId} onChange={(e) => { setCaseId(e.target.value); setMessage(null); setApiError(null) }}>
          <option value="">Select a case…</option>
          {cases.map((c) => <option key={c.id} value={c.id}>{c.caseNumber} — {c.title}</option>)}
        </select>
      </label>

      <h2>Free slots</h2>
      <SlotPicker caseId={caseId ? Number(caseId) : null} value={slot} onChange={setSlot} refreshKey={refreshKey} />

      <label>
        Venue (optional, defaults to the judge's courtroom)
        <input value={venue} maxLength={60} onChange={(e) => setVenue(e.target.value)} />
      </label>

      {message && <SuccessBox>{message}</SuccessBox>}
      {formError && <p className="error" role="alert">{formError}</p>}
      <ErrorBox error={apiError} />
      <div className="actions">
        <button type="button" disabled={busy} onClick={() => void submit()}>
          {busy ? 'Saving…' : 'Propose hearing'}
        </button>
      </div>
    </section>
  )
}
