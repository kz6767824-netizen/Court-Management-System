// UC-04 Assign Judge & Lawyer (Administrator): pick a case, then assign/replace its judge and each party's counsel.
import { useCallback, useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { casesApi, lookupApi } from '../../api/client'
import type { CaseProgress, CaseSummary, LookupItem } from '../../api/types'
import { ErrorBox, StatusBadge, SuccessBox } from '../../components/Feedback'

export function AssignmentPage() {
  const [params, setParams] = useSearchParams()
  const caseId = params.get('caseId') ?? ''

  const [cases, setCases] = useState<CaseSummary[]>([])
  const [judges, setJudges] = useState<LookupItem[]>([])
  const [lawyers, setLawyers] = useState<LookupItem[]>([])
  const [loadError, setLoadError] = useState<unknown>(null)

  const [detail, setDetail] = useState<CaseProgress | null>(null)
  const [detailError, setDetailError] = useState<unknown>(null)

  const [judgeId, setJudgeId] = useState('')
  const [lawyerByParty, setLawyerByParty] = useState<Record<number, string>>({})
  const [busy, setBusy] = useState(false)
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [message, setMessage] = useState<string | null>(null)

  useEffect(() => {
    Promise.all([casesApi.search(), lookupApi.list('judges'), lookupApi.list('lawyers')])
      .then(([c, j, l]) => { setCases(c); setJudges(j); setLawyers(l) })
      .catch(setLoadError)
  }, [])

  const loadDetail = useCallback(async (id: string) => {
    setDetailError(null)
    if (!id) { setDetail(null); return }
    try {
      setDetail(await casesApi.progress(Number(id)))
    } catch (err) {
      setDetail(null)
      setDetailError(err)
    }
  }, [])

  useEffect(() => {
    setJudgeId(''); setLawyerByParty({}); setFormError(null); setApiError(null); setMessage(null)
    void loadDetail(caseId)
  }, [caseId, loadDetail])

  function chooseCase(id: string) {
    setParams(id ? { caseId: id } : {})
  }

  // UC-04 extension: nothing selected / same judge selected again
  async function submitJudge() {
    setApiError(null); setMessage(null)
    if (!judgeId) { setFormError('Select a judge.'); return }
    setFormError(null)
    setBusy(true)
    try {
      await casesApi.assignJudge(Number(caseId), { judgeId: Number(judgeId) })
      const name = judges.find((j) => String(j.id) === judgeId)?.name ?? 'The judge'
      setMessage(`${name} is now the judge of this case. Open future hearings were moved to the new judge.`)
      setJudgeId('')
      await loadDetail(caseId)
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  async function submitCounsel(partyId: number) {
    setApiError(null); setMessage(null)
    const lawyer = lawyerByParty[partyId]
    if (!lawyer) { setFormError('Select a lawyer for that party.'); return }
    setFormError(null)
    setBusy(true)
    try {
      await casesApi.assignCounsel(Number(caseId), { casePartyId: partyId, lawyerId: Number(lawyer) })
      const name = lawyers.find((l) => String(l.id) === lawyer)?.name ?? 'The lawyer'
      setMessage(`${name} now represents this party.`)
      setLawyerByParty((m) => ({ ...m, [partyId]: '' }))
      await loadDetail(caseId)
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <section className="panel">
      <h1>Assign Judge &amp; Lawyer</h1>
      <p className="muted">UC-04: assigning a new judge ends the previous assignment and moves the case's open future hearings.</p>
      <ErrorBox error={loadError} />

      <label>
        Case
        <select value={caseId} onChange={(e) => chooseCase(e.target.value)}>
          <option value="">Select a case…</option>
          {cases.map((c) => <option key={c.id} value={c.id}>{c.caseNumber} — {c.title}</option>)}
        </select>
      </label>
      <ErrorBox error={detailError} />

      {detail && (
        <>
          <div className="title-row">
            <h2>{detail.caseNumber}</h2>
            <StatusBadge status={detail.status} />
            <Link to={`/cases/${detail.caseId}`} className="btn-link">Open case</Link>
          </div>
          <dl className="facts">
            <div><dt>Title</dt><dd>{detail.title}</dd></div>
            <div><dt>Current judge</dt><dd>{detail.judge ?? 'Not assigned'}</dd></div>
            <div><dt>Hearings</dt><dd>{detail.hearings.length}</dd></div>
          </dl>

          {message && <SuccessBox>{message}</SuccessBox>}
          {formError && <p className="error" role="alert">{formError}</p>}
          <ErrorBox error={apiError} />

          <h2>Judge</h2>
          <div className="party-row">
            <label>
              {detail.judge ? 'Replace judge with' : 'Assign judge'}
              <select value={judgeId} onChange={(e) => setJudgeId(e.target.value)}>
                <option value="">Select…</option>
                {judges.map((j) => <option key={j.id} value={j.id}>{j.name} ({j.number})</option>)}
              </select>
            </label>
            <button type="button" disabled={busy} onClick={() => void submitJudge()}>
              {detail.judge ? 'Reassign judge' : 'Assign judge'}
            </button>
          </div>

          <h2>Counsel</h2>
          <div className="table-wrap">
            <table>
              <thead>
                <tr><th>Party</th><th>Role</th><th>Current lawyer</th><th>Assign lawyer</th><th></th></tr>
              </thead>
              <tbody>
                {detail.parties.map((p) => (
                  <tr key={p.id}>
                    <td>{p.name}</td>
                    <td>{p.partyRole === 'PLAINTIFF' ? 'Plaintiff' : 'Defendant'}</td>
                    <td>{p.counsel ?? 'None'}</td>
                    <td>
                      <select
                        aria-label={`Lawyer for ${p.name}`}
                        value={lawyerByParty[p.id] ?? ''}
                        onChange={(e) => setLawyerByParty((m) => ({ ...m, [p.id]: e.target.value }))}
                      >
                        <option value="">Select…</option>
                        {lawyers.map((l) => <option key={l.id} value={l.id}>{l.name} ({l.number})</option>)}
                      </select>
                    </td>
                    <td>
                      <button type="button" disabled={busy} onClick={() => void submitCounsel(p.id)}>
                        {p.counsel ? 'Replace' : 'Assign'}
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </>
      )}
    </section>
  )
}
