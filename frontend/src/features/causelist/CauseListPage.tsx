// UC-08 Cause list. Clerks generate a preview for a date and publish it; every other role reads the published list.
import { useCallback, useEffect, useState } from 'react'
import { Link } from 'react-router-dom'
import { causeListsApi } from '../../api/client'
import type { CauseList } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ErrorBox, SuccessBox } from '../../components/Feedback'
import { fmtDate, fmtDateTime, todayIso } from '../../lib/format'

export function CauseListPage() {
  const { user } = useAuth()
  const isClerk = user?.role === 'CLERK'
  const [date, setDate] = useState(todayIso())
  const [lists, setLists] = useState<CauseList[] | null>(null)
  const [loadError, setLoadError] = useState<unknown>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [message, setMessage] = useState<string | null>(null)
  const [busy, setBusy] = useState(false)

  const load = useCallback(async () => {
    setLoadError(null)
    if (!date) { setLists(null); return }
    try {
      setLists(await causeListsApi.byDate(date))
    } catch (err) {
      setLists(null)
      setLoadError(err)
    }
  }, [date])

  useEffect(() => { setMessage(null); setApiError(null); void load() }, [load])

  async function run(action: () => Promise<CauseList>, done: (l: CauseList) => string) {
    setApiError(null); setMessage(null)
    setBusy(true)
    try {
      const l = await action()
      setMessage(done(l))
      await load()
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  const hasPublished = !!lists?.some((l) => l.published)

  return (
    <section className="panel">
      <h1>Cause List</h1>
      <p className="muted">
        UC-08: the scheduled hearings of one day in time order.
        {isClerk ? ' Generate a preview, then publish it so everyone can read it.' : ' Only published lists are shown.'}
      </p>
      <div className="no-print">
        <label>
          Date
          <input type="date" value={date} onChange={(e) => setDate(e.target.value)} />
        </label>
        <ErrorBox error={loadError} />
        {message && <SuccessBox>{message}</SuccessBox>}
        <ErrorBox error={apiError} />
        {isClerk && !hasPublished && (
          <div className="actions">
            <button type="button" disabled={busy || !date} onClick={() => void run(() => causeListsApi.generate(date),
              (l) => `Cause list ${l.listNumber} generated with ${l.entries.length} hearing(s). Check it, then publish.`)}>
              {lists && lists.length > 0 ? 'Regenerate preview' : 'Generate cause list'}
            </button>
          </div>
        )}
      </div>

      {!lists && !loadError && <p className="muted">Loading…</p>}
      {lists && lists.length === 0 && (
        <p className="muted">{isClerk ? 'No cause list exists for this date yet.' : 'No cause list has been published for this date.'}</p>
      )}
      {lists?.map((l) => (
        <div key={l.id} className="subpanel">
          <div className="title-row">
            <h2>{l.listNumber} — {fmtDate(l.hearingDate)}</h2>
            <span className={`badge ${l.published ? 'badge-published' : 'badge-draft'}`}>
              {l.published ? 'Published' : 'Draft (not published)'}
            </span>
          </div>
          <p className="muted">Generated {fmtDateTime(l.generatedAt)}</p>
          {l.entries.length === 0 ? (
            <p className="muted">No scheduled hearings on this date.</p>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr><th>#</th><th>Time</th><th>Hearing</th><th>Case</th><th>Judge</th><th>Venue</th></tr>
                </thead>
                <tbody>
                  {l.entries.map((e) => (
                    <tr key={e.sequenceNumber}>
                      <td>{e.sequenceNumber}</td>
                      <td>{e.hearing.scheduledAt ? e.hearing.scheduledAt.slice(11, 16) : '-'}</td>
                      <td>{e.hearing.hearingNumber}</td>
                      <td><Link to={`/cases/${e.hearing.caseId}`}>{e.hearing.caseNumber}</Link><div className="muted">{e.hearing.caseTitle}</div></td>
                      <td>{e.hearing.judge ?? '-'}</td>
                      <td>{e.hearing.venue ?? '-'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
          <div className="actions no-print">
            {isClerk && !l.published && (
              <button type="button" disabled={busy} onClick={() => void run(() => causeListsApi.publish(l.id),
                (x) => `Cause list ${x.listNumber} is published.`)}>
                Publish
              </button>
            )}
            <button type="button" className="btn-secondary" onClick={() => window.print()}>Print</button>
          </div>
        </div>
      ))}
    </section>
  )
}
