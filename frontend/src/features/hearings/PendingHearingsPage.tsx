// UC-06 (judge side): approve the hearings the clerk proposed for the judge's cases.
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { hearingsApi } from '../../api/client'
import type { Hearing } from '../../api/types'
import { ErrorBox, SuccessBox } from '../../components/Feedback'
import { fmtDateTime } from '../../lib/format'

export function PendingHearingsPage() {
  const [items, setItems] = useState<Hearing[] | null>(null)
  const [loadError, setLoadError] = useState<unknown>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [message, setMessage] = useState<string | null>(null)
  const [busyId, setBusyId] = useState<number | null>(null)

  const load = useCallback(async () => {
    setLoadError(null)
    try {
      setItems(await hearingsApi.pending())
    } catch (err) {
      setLoadError(err)
    }
  }, [])

  useEffect(() => { void load() }, [load])

  async function approve(h: Hearing) {
    setApiError(null); setMessage(null)
    setBusyId(h.id)
    try {
      await hearingsApi.approve(h.id)
      setMessage(`Hearing ${h.hearingNumber} is scheduled for ${fmtDateTime(h.scheduledAt)}.`)
      await load()
    } catch (err) {
      setApiError(err)
    } finally {
      setBusyId(null)
    }
  }

  return (
    <section className="panel">
      <h1>Pending Hearings</h1>
      <p className="muted">
        Approve a hearing to schedule it. If the proposed date does not suit you, ask the clerk to change it:
        the clerk can reschedule a pending hearing.
      </p>
      <ErrorBox error={loadError} />
      {message && <SuccessBox>{message}</SuccessBox>}
      <ErrorBox error={apiError} />
      {!items && !loadError && <p className="muted">Loading…</p>}
      {items && items.length === 0 && <p className="muted">No hearings are waiting for your approval.</p>}
      {items && items.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Hearing</th><th>Case</th><th>Proposed for</th><th>Venue</th><th></th></tr>
            </thead>
            <tbody>
              {items.map((h) => (
                <tr key={h.id}>
                  <td>{h.hearingNumber}</td>
                  <td><Link to={`/cases/${h.caseId}`}>{h.caseNumber}</Link><div className="muted">{h.caseTitle}</div></td>
                  <td>{fmtDateTime(h.scheduledAt)}</td>
                  <td>{h.venue ?? '-'}</td>
                  <td>
                    <button type="button" disabled={busyId === h.id} onClick={() => void approve(h)}>
                      {busyId === h.id ? 'Approving…' : 'Approve'}
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
