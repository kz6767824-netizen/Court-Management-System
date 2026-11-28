import { ApiError } from '../api/client'
import type { CaseStatus } from '../api/types'
import { CASE_STATUS_LABELS } from '../lib/format'

export function ErrorBox({ error }: { error: unknown }) {
  if (!error) return null
  const message = error instanceof ApiError ? error.message : 'Something went wrong. Please try again.'
  const details = error instanceof ApiError ? error.details : []
  return (
    <div className="alert alert-error" role="alert">
      <strong>{message}</strong>
      {details.length > 0 && (
        <ul>
          {details.map((d) => (
            <li key={d}>{d}</li>
          ))}
        </ul>
      )}
    </div>
  )
}

export function SuccessBox({ children }: { children: React.ReactNode }) {
  return <div className="alert alert-success" role="status">{children}</div>
}

export function StatusBadge({ status }: { status: CaseStatus }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{CASE_STATUS_LABELS[status]}</span>
}
