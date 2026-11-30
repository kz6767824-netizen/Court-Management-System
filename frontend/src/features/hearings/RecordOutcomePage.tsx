// UC-09 Record Hearing Outcome (judge for own cases; a clerk may also record it). Only SCHEDULED hearings can get one.
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { hearingsApi } from '../../api/client'
import type { Hearing } from '../../api/types'
import { ErrorBox, SuccessBox } from '../../components/Feedback'
import { fmtDateTime, humanize } from '../../lib/format'

const OUTCOME_TYPES = [
  'NEXT_DATE_GIVEN',
  'EVIDENCE_RECORDED',
  'ARGUMENTS_HEARD',
  'JUDGMENT_RESERVED',
  'DISPOSED',
  'OTHER',
]

export function RecordOutcomePage() {
  const [items, setItems] = useState<Hearing[] | null>(null)
  const [loadError, setLoadError] = useState<unknown>(null)
  const [selectedId, setSelectedId] = useState('')
  const [outcomeType, setOutcomeType] = useState(OUTCOME_TYPES[0])
  const [details, setDetails] = useState('')
  const [busy, setBusy] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [message, setMessage] = useState<string | null>(null)

  const load = useCallback(async () => {
    setLoadError(null)
    try {
      setItems(await hearingsApi.list({ status: 'SCHEDULED' }))
    } catch (err) {
      setLoadError(err)
    }
  }, [])

  useEffect(() => { void load() }, [load])

  const selected = items?.find((h) => String(h.id) === selectedId) ?? null

  async function submit() {
    setApiError(null); setMessage(null)
    if (!selected) { setFormError('Select a hearing.'); return }
    setFormError(null)
    setBusy(true)
    try {
      await hearingsApi.recordOutcome(selected.id, { outcomeType, details: details.trim() || undefined })
      setMessage(`Outcome recorded for ${selected.hearingNumber}. The hearing is now completed.`)
      setSelectedId('')
      setDetails('')
      await load()
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="panel">
      <h1>Record Hearing Outcome</h1>
      <p className="muted">
        UC-09: the hearing becomes completed. Recording an outcome does not change the case status;
        use "Update status" on the case page for that.
      </p>
      <ErrorBox error={loadError} />
      {!items && !loadError && <p className="muted">Loading…</p>}
      {items && items.length === 0 && <p className="muted">There are no scheduled hearings waiting for an outcome.</p>}
      {message && <SuccessBox>{message}</SuccessBox>}
      {items && items.length > 0 && (
        <>
          <label>
            Hearing
            <select value={selectedId} onChange={(e) => { setSelectedId(e.target.value); setMessage(null) }}>
              <option value="">Select a hearing…</option>
              {items.map((h) => (
                <option key={h.id} value={h.id}>
                  {h.hearingNumber} — {h.caseNumber} — {fmtDateTime(h.scheduledAt)}
                </option>
              ))}
            </select>
          </label>
          {selected && (
            <p className="muted">
              <Link to={`/cases/${selected.caseId}`}>{selected.caseNumber}</Link> {selected.caseTitle}, before {selected.judge}
            </p>
          )}
          <label>
            Outcome
            <select value={outcomeType} onChange={(e) => setOutcomeType(e.target.value)}>
              {OUTCOME_TYPES.map((t) => <option key={t} value={t}>{humanize(t)}</option>)}
            </select>
          </label>
          <label>
            Details (optional)
            <textarea rows={4} maxLength={2000} value={details} onChange={(e) => setDetails(e.target.value)} />
          </label>
          {formError && <p className="error" role="alert">{formError}</p>}
          <ErrorBox error={apiError} />
          <div className="actions">
            <button type="button" disabled={busy} onClick={() => void submit()}>
              {busy ? 'Saving…' : 'Record outcome'}
            </button>
          </div>
        </>
      )}
    </section>
  )
}
