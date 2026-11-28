// UC-11 View Assigned Cases (judge) and the case list of UC-10 (lawyer, litigant). Backend scopes by role.
import { useEffect, useState } from 'react'
import { casesApi } from '../../api/client'
import type { CaseSummary } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ErrorBox } from '../../components/Feedback'
import { CaseTable } from './SearchCasesPage'

export function MyCasesPage() {
  const { user } = useAuth()
  const [cases, setCases] = useState<CaseSummary[] | null>(null)
  const [error, setError] = useState<unknown>(null)

  useEffect(() => {
    casesApi.myCases().then(setCases).catch(setError)
  }, [])

  const heading = user?.role === 'JUDGE' ? 'My Assigned Cases' : 'My Cases'

  return (
    <section className="panel">
      <h1>{heading}</h1>
      <ErrorBox error={error} />
      {!cases && !error && <p className="muted">Loading…</p>}
      {cases && cases.length === 0 && <p className="muted">You have no cases yet.</p>}
      {cases && cases.length > 0 && <CaseTable cases={cases} />}
    </section>
  )
}
