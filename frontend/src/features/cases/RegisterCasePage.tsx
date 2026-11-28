// UC-02 Register New Case (Court Clerk): enter case details, add parties (+ optional counsel), submit.
import { useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { casesApi, lookupApi } from '../../api/client'
import type { CaseSummary, LookupItem, PartyRole } from '../../api/types'
import { ErrorBox, SuccessBox } from '../../components/Feedback'
import { todayIso } from '../../lib/format'
import { CASE_TYPES } from './caseTypes'

interface PartyRow { litigantId: string; partyRole: PartyRole; lawyerId: string }

const emptyParty = (role: PartyRole): PartyRow => ({ litigantId: '', partyRole: role, lawyerId: '' })

export function RegisterCasePage() {
  const [litigants, setLitigants] = useState<LookupItem[]>([])
  const [lawyers, setLawyers] = useState<LookupItem[]>([])
  const [loadError, setLoadError] = useState<unknown>(null)

  const [caseType, setCaseType] = useState<string>(CASE_TYPES[0])
  const [title, setTitle] = useState('')
  const [description, setDescription] = useState('')
  const [filingDate, setFilingDate] = useState(todayIso())
  const [parties, setParties] = useState<PartyRow[]>([emptyParty('PLAINTIFF'), emptyParty('DEFENDANT')])

  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [submitting, setSubmitting] = useState(false)
  const [created, setCreated] = useState<CaseSummary | null>(null)

  useEffect(() => {
    Promise.all([lookupApi.list('litigants'), lookupApi.list('lawyers')])
      .then(([l, w]) => { setLitigants(l); setLawyers(w) })
      .catch(setLoadError)
  }, [])

  function updateParty(i: number, patch: Partial<PartyRow>) {
    setParties((rows) => rows.map((r, idx) => (idx === i ? { ...r, ...patch } : r)))
  }

  function reset() {
    setTitle(''); setDescription(''); setFilingDate(todayIso()); setCaseType(CASE_TYPES[0])
    setParties([emptyParty('PLAINTIFF'), emptyParty('DEFENDANT')])
    setCreated(null); setFormError(null); setApiError(null)
  }

  // UC-02 extension: mandatory details missing / parties incomplete
  function validate(): string | null {
    if (!title.trim()) return 'Case title is required.'
    if (!filingDate) return 'Filing date is required.'
    if (parties.some((p) => !p.litigantId)) return 'Select a litigant for every party row (or remove the row).'
    const ids = parties.map((p) => p.litigantId)
    if (new Set(ids).size !== ids.length) return 'The same litigant cannot be added twice.'
    if (!parties.some((p) => p.partyRole === 'PLAINTIFF')) return 'At least one plaintiff is required.'
    if (!parties.some((p) => p.partyRole === 'DEFENDANT')) return 'At least one defendant is required.'
    return null
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setApiError(null)
    const problem = validate()
    setFormError(problem)
    if (problem) return
    setSubmitting(true)
    try {
      const result = await casesApi.register({
        caseType,
        title: title.trim(),
        description: description.trim() || undefined,
        filingDate,
        parties: parties.map((p) => ({
          litigantId: Number(p.litigantId),
          partyRole: p.partyRole,
          lawyerId: p.lawyerId ? Number(p.lawyerId) : undefined,
        })),
      })
      setCreated(result)
    } catch (err) {
      setApiError(err)
    } finally {
      setSubmitting(false)
    }
  }

  if (created) {
    return (
      <section className="panel">
        <h1>Register New Case</h1>
        <SuccessBox>
          Case registered. Case number: <strong>{created.caseNumber}</strong>
        </SuccessBox>
        <div className="row-left">
          <Link to={`/cases/${created.id}`} className="btn-link">Open case</Link>
          <button type="button" className="btn-secondary" onClick={reset}>Register another case</button>
        </div>
      </section>
    )
  }

  return (
    <section className="panel">
      <h1>Register New Case</h1>
      <p className="muted">UC-02: a case number is generated automatically when you submit.</p>
      <ErrorBox error={loadError} />
      <form onSubmit={onSubmit} noValidate>
        <div className="grid-2">
          <label>
            Case type
            <select value={caseType} onChange={(e) => setCaseType(e.target.value)}>
              {CASE_TYPES.map((t) => <option key={t} value={t}>{t}</option>)}
            </select>
          </label>
          <label>
            Filing date
            <input type="date" value={filingDate} onChange={(e) => setFilingDate(e.target.value)} />
          </label>
        </div>
        <label>
          Case title
          <input value={title} onChange={(e) => setTitle(e.target.value)} maxLength={200} placeholder="e.g. Ali v. Khan" />
        </label>
        <label>
          Description (optional)
          <textarea rows={3} value={description} onChange={(e) => setDescription(e.target.value)} maxLength={2000} />
        </label>

        <h2>Parties</h2>
        {parties.map((p, i) => (
          <div className="party-row" key={i}>
            <label>
              Litigant
              <select value={p.litigantId} onChange={(e) => updateParty(i, { litigantId: e.target.value })}>
                <option value="">Select…</option>
                {litigants.map((l) => <option key={l.id} value={l.id}>{l.name} ({l.number})</option>)}
              </select>
            </label>
            <label>
              Role
              <select value={p.partyRole} onChange={(e) => updateParty(i, { partyRole: e.target.value as PartyRole })}>
                <option value="PLAINTIFF">Plaintiff</option>
                <option value="DEFENDANT">Defendant</option>
              </select>
            </label>
            <label>
              Lawyer (optional)
              <select value={p.lawyerId} onChange={(e) => updateParty(i, { lawyerId: e.target.value })}>
                <option value="">None</option>
                {lawyers.map((l) => <option key={l.id} value={l.id}>{l.name} ({l.number})</option>)}
              </select>
            </label>
            <button
              type="button"
              className="btn-secondary"
              disabled={parties.length <= 2}
              onClick={() => setParties((rows) => rows.filter((_, idx) => idx !== i))}
              aria-label={`Remove party ${i + 1}`}
            >
              Remove
            </button>
          </div>
        ))}
        <button type="button" className="btn-secondary" onClick={() => setParties((rows) => [...rows, emptyParty('DEFENDANT')])}>
          + Add party
        </button>

        {formError && <p className="error" role="alert">{formError}</p>}
        <ErrorBox error={apiError} />
        <div className="row-left">
          <button type="submit" disabled={submitting}>{submitting ? 'Registering…' : 'Register case'}</button>
        </div>
      </form>
    </section>
  )
}
