// UC-03 Search / Retrieve Case. Results are already limited to what the user's role may see (backend).
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link } from 'react-router-dom'
import { casesApi } from '../../api/client'
import type { CaseSearchParams, CaseStatus, CaseSummary } from '../../api/types'
import { ErrorBox, StatusBadge } from '../../components/Feedback'
import { CASE_STATUS_LABELS, fmtDateTime } from '../../lib/format'
import { CASE_TYPES } from './caseTypes'

const STATUSES = Object.keys(CASE_STATUS_LABELS) as CaseStatus[]

export function SearchCasesPage() {
  const [filters, setFilters] = useState({ caseNumber: '', caseType: '', status: '', party: '', from: '', to: '' })
  const [results, setResults] = useState<CaseSummary[] | null>(null)
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<unknown>(null)
  const [dateError, setDateError] = useState<string | null>(null)

  const runSearch = useCallback(async (f: typeof filters) => {
    const params: CaseSearchParams = {
      caseNumber: f.caseNumber.trim() || undefined,
      caseType: f.caseType || undefined,
      status: (f.status || undefined) as CaseStatus | undefined,
      party: f.party.trim() || undefined,
      from: f.from || undefined,
      to: f.to || undefined,
    }
    setLoading(true)
    setError(null)
    try {
      setResults(await casesApi.search(params))
    } catch (err) {
      setError(err)
      setResults(null)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => {
    void runSearch({ caseNumber: '', caseType: '', status: '', party: '', from: '', to: '' })
  }, [runSearch])

  function onSubmit(e: FormEvent) {
    e.preventDefault()
    if (filters.from && filters.to && filters.from > filters.to) {
      setDateError('"From" date must not be after "To" date.')
      return
    }
    setDateError(null)
    void runSearch(filters)
  }

  function onClear() {
    const cleared = { caseNumber: '', caseType: '', status: '', party: '', from: '', to: '' }
    setFilters(cleared)
    setDateError(null)
    void runSearch(cleared)
  }

  const set = (k: keyof typeof filters) => (e: React.ChangeEvent<HTMLInputElement | HTMLSelectElement>) =>
    setFilters((f) => ({ ...f, [k]: e.target.value }))

  return (
    <>
      <section className="panel">
        <h1>Search Cases</h1>
        <form onSubmit={onSubmit} noValidate>
          <div className="grid-3">
            <label>Case number<input value={filters.caseNumber} onChange={set('caseNumber')} placeholder="CASE-2026-0001" /></label>
            <label>Party name<input value={filters.party} onChange={set('party')} /></label>
            <label>
              Case type
              <select value={filters.caseType} onChange={set('caseType')}>
                <option value="">Any</option>
                {CASE_TYPES.map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
            </label>
            <label>
              Status
              <select value={filters.status} onChange={set('status')}>
                <option value="">Any</option>
                {STATUSES.map((s) => <option key={s} value={s}>{CASE_STATUS_LABELS[s]}</option>)}
              </select>
            </label>
            <label>Filed from<input type="date" value={filters.from} onChange={set('from')} /></label>
            <label>Filed to<input type="date" value={filters.to} onChange={set('to')} /></label>
          </div>
          {dateError && <p className="error" role="alert">{dateError}</p>}
          <div className="row-left">
            <button type="submit" disabled={loading}>{loading ? 'Searching…' : 'Search'}</button>
            <button type="button" className="btn-secondary" onClick={onClear}>Clear</button>
          </div>
        </form>
      </section>

      <ErrorBox error={error} />
      {results && (
        <section className="panel">
          {results.length === 0 ? (
            <p className="muted">No cases match your search.</p>
          ) : (
            <CaseTable cases={results} />
          )}
        </section>
      )}
    </>
  )
}

export function CaseTable({ cases }: { cases: CaseSummary[] }) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr><th>Case number</th><th>Title</th><th>Parties</th><th>Type</th><th>Next hearing</th><th>Status</th></tr>
        </thead>
        <tbody>
          {cases.map((c) => (
            <tr key={c.id}>
              <td><Link to={`/cases/${c.id}`}>{c.caseNumber}</Link></td>
              <td>{c.title}</td>
              <td>{c.parties?.join(' vs ') ?? '-'}</td>
              <td>{c.caseType}</td>
              <td>{fmtDateTime(c.nextHearing)}</td>
              <td><StatusBadge status={c.status} /></td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
