// UC-03 open a case, UC-10 progress + history (read-only for lawyer/litigant),
// UC-05 update case status (Court Clerk and assigned Judge only).
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link, useParams } from 'react-router-dom'
import { casesApi } from '../../api/client'
import type { CaseProgress, CaseStatus } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ErrorBox, StatusBadge, SuccessBox } from '../../components/Feedback'
import { CASE_STATUS_LABELS, HEARING_STATUS_LABELS, fmtDate, fmtDateTime, humanize } from '../../lib/format'

export function CaseDetailPage() {
  const { id } = useParams()
  const caseId = Number(id)
  const { user } = useAuth()
  const canChangeStatus = user?.role === 'CLERK' || user?.role === 'JUDGE'

  const [data, setData] = useState<CaseProgress | null>(null)
  const [transitions, setTransitions] = useState<CaseStatus[]>([])
  const [error, setError] = useState<unknown>(null)

  const load = useCallback(async () => {
    setError(null)
    try {
      const progress = await casesApi.progress(caseId)
      setData(progress)
      if (canChangeStatus) setTransitions(await casesApi.allowedTransitions(caseId))
    } catch (err) {
      setError(err)
    }
  }, [caseId, canChangeStatus])

  useEffect(() => {
    if (Number.isNaN(caseId)) { setError(new Error('Invalid case id')); return }
    void load()
  }, [caseId, load])

  if (error && !data) {
    return (
      <section className="panel">
        <ErrorBox error={error} />
        <Link to="/cases">Back to search</Link>
      </section>
    )
  }
  if (!data) return <p className="center-note">Loading…</p>

  return (
    <>
      <section className="panel">
        <div className="title-row">
          <h1>{data.caseNumber}</h1>
          <StatusBadge status={data.status} />
        </div>
        <p><strong>{data.title}</strong></p>
        <dl className="facts">
          <div><dt>Type</dt><dd>{data.caseType}</dd></div>
          <div><dt>Filed</dt><dd>{fmtDate(data.filingDate)}</dd></div>
          <div><dt>Judge</dt><dd>{data.judge ?? 'Not assigned yet'}</dd></div>
        </dl>
        {data.description && <p className="muted">{data.description}</p>}
      </section>

      <section className="panel">
        <h2>Parties</h2>
        <div className="table-wrap">
          <table>
            <thead><tr><th>Name</th><th>Role</th><th>Counsel</th></tr></thead>
            <tbody>
              {data.parties.map((p) => (
                <tr key={p.id}>
                  <td>{p.name}</td>
                  <td>{humanize(p.partyRole)}</td>
                  <td>{p.counsel ?? 'None'}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </section>

      {canChangeStatus && (
        <StatusChangePanel caseId={caseId} current={data.status} transitions={transitions} onChanged={load} />
      )}

      <section className="panel">
        <h2>Hearings</h2>
        {data.hearings.length === 0 ? (
          <p className="muted">No hearings yet.</p>
        ) : (
          <div className="table-wrap">
            <table>
              <thead><tr><th>Hearing</th><th>Date &amp; time</th><th>Venue</th><th>Status</th><th>Outcome</th></tr></thead>
              <tbody>
                {data.hearings.map((h) => (
                  <tr key={h.id}>
                    <td>{h.hearingNumber}</td>
                    <td>{fmtDateTime(h.scheduledAt)}</td>
                    <td>{h.venue ?? '-'}</td>
                    <td>{HEARING_STATUS_LABELS[h.status]}</td>
                    <td>
                      {h.outcome
                        ? `${humanize(h.outcome.outcomeType)}${h.outcome.details ? `: ${h.outcome.details}` : ''}`
                        : '-'}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </section>

      <section className="panel">
        <h2>Case history</h2>
        {data.history.length === 0 ? (
          <p className="muted">No history recorded.</p>
        ) : (
          <ol className="timeline">
            {data.history.map((h) => (
              <li key={h.id}>
                <time>{fmtDateTime(h.occurredAt)}</time>
                <span>
                  <strong>{humanize(h.eventType)}</strong>: {h.description}
                  {h.resultingStatus && <em> → {CASE_STATUS_LABELS[h.resultingStatus]}</em>}
                </span>
              </li>
            ))}
          </ol>
        )}
      </section>
    </>
  )
}

// UC-05: only transitions allowed by the backend are offered; the backend re-checks and returns 409 otherwise.
function StatusChangePanel(props: {
  caseId: number
  current: CaseStatus
  transitions: CaseStatus[]
  onChanged: () => Promise<void>
}) {
  const { caseId, current, transitions, onChanged } = props
  const [newStatus, setNewStatus] = useState<CaseStatus | ''>('')
  const [reason, setReason] = useState('')
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [done, setDone] = useState<string | null>(null)
  const [submitting, setSubmitting] = useState(false)

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setDone(null)
    setApiError(null)
    if (!newStatus) { setFormError('Select the new status.'); return }
    if (!reason.trim()) { setFormError('Please enter a reason for the change.'); return }
    setFormError(null)
    setSubmitting(true)
    try {
      await casesApi.updateStatus(caseId, { newStatus, reason: reason.trim() })
      setDone(`Status changed from ${CASE_STATUS_LABELS[current]} to ${CASE_STATUS_LABELS[newStatus]}.`)
      setNewStatus('')
      setReason('')
      await onChanged()
    } catch (err) {
      setApiError(err)
      await onChanged() // refresh in case someone else changed the case meanwhile
    } finally {
      setSubmitting(false)
    }
  }

  return (
    <section className="panel">
      <h2>Update status</h2>
      {done && <SuccessBox>{done}</SuccessBox>}
      {transitions.length === 0 ? (
        <p className="muted">No further status changes are allowed from {CASE_STATUS_LABELS[current]}.</p>
      ) : (
        <form onSubmit={onSubmit} noValidate>
          <div className="grid-2">
            <label>
              New status
              <select value={newStatus} onChange={(e) => setNewStatus(e.target.value as CaseStatus | '')}>
                <option value="">Select…</option>
                {transitions.map((s) => <option key={s} value={s}>{CASE_STATUS_LABELS[s]}</option>)}
              </select>
            </label>
            <label>
              Reason
              <input value={reason} onChange={(e) => setReason(e.target.value)} maxLength={300} />
            </label>
          </div>
          {formError && <p className="error" role="alert">{formError}</p>}
          <ErrorBox error={apiError} />
          <div className="row-left">
            <button type="submit" disabled={submitting}>{submitting ? 'Saving…' : 'Update status'}</button>
          </div>
        </form>
      )}
    </section>
  )
}
