import type { HearingStatus } from '../../api/types'
import { HEARING_STATUS_LABELS } from '../../lib/format'

export function HearingBadge({ status }: { status: HearingStatus }) {
  return <span className={`badge badge-${status.toLowerCase()}`}>{HEARING_STATUS_LABELS[status]}</span>
}
