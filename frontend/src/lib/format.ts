import type { CaseStatus, HearingStatus } from '../api/types'

export function fmtDate(iso?: string | null): string {
  if (!iso) return '-'
  const d = new Date(iso.length === 10 ? `${iso}T00:00:00` : iso)
  return Number.isNaN(d.getTime()) ? iso : d.toLocaleDateString('en-GB', { day: '2-digit', month: 'short', year: 'numeric' })
}

export function fmtDateTime(iso?: string | null): string {
  if (!iso) return '-'
  const d = new Date(iso)
  return Number.isNaN(d.getTime())
    ? iso
    : d.toLocaleString('en-GB', { day: '2-digit', month: 'short', year: 'numeric', hour: '2-digit', minute: '2-digit' })
}

export function todayIso(): string {
  const d = new Date()
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}`
}

export const CASE_STATUS_LABELS: Record<CaseStatus, string> = {
  FILED: 'Filed',
  IN_PROGRESS: 'In progress',
  JUDGMENT_RESERVED: 'Judgment reserved',
  DISPOSED: 'Disposed',
  CLOSED: 'Closed',
}

export const HEARING_STATUS_LABELS: Record<HearingStatus, string> = {
  PENDING: 'Pending approval',
  SCHEDULED: 'Scheduled',
  ADJOURNED: 'Adjourned',
  COMPLETED: 'Completed',
}

export function humanize(code: string): string {
  const s = code.replace(/_/g, ' ').toLowerCase()
  return s.charAt(0).toUpperCase() + s.slice(1)
}
