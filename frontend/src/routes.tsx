// Route registry. One entry per screen.
// HOW TO USE: when you build the page for your use case, replace `element: <ComingSoon .../>`
// with your component (imported from src/features/<module>/). Do not rename paths or change `roles`
// without telling the monitor. Entries with `card` appear on the role dashboard.
import type { ReactElement } from 'react'
import type { Role } from './api/types'
import { ComingSoon } from './pages/ComingSoon'
import { AssignmentPage } from './features/assignment/AssignmentPage'
import { CauseListPage } from './features/causelist/CauseListPage'
import { ManageHearingsPage } from './features/hearings/ManageHearingsPage'
import { PendingHearingsPage } from './features/hearings/PendingHearingsPage'
import { RecordOutcomePage } from './features/hearings/RecordOutcomePage'
import { ScheduleHearingPage } from './features/hearings/ScheduleHearingPage'
import { UsersPage } from './features/users/UsersPage'
import { CaseDetailPage } from './features/cases/CaseDetailPage'
import { MyCasesPage } from './features/cases/MyCasesPage'
import { RegisterCasePage } from './features/cases/RegisterCasePage'
import { SearchCasesPage } from './features/cases/SearchCasesPage'

export interface AppRoute {
  path: string
  roles: Role[]
  title: string
  uc: string
  element: ReactElement
  /** dashboard card description; omit to hide from the dashboard (e.g. detail pages) */
  card?: string
}

const ALL: Role[] = ['ADMIN', 'CLERK', 'JUDGE', 'LAWYER', 'LITIGANT']

export const appRoutes: AppRoute[] = [
  // --- Administrator ---
  {
    path: '/admin/users', roles: ['ADMIN'], title: 'Manage Users & Roles', uc: 'UC-12',
    card: 'Create, update, deactivate accounts and assign roles',
    element: <UsersPage />,
  },
  {
    path: '/admin/assignments', roles: ['ADMIN'], title: 'Assign Judge & Lawyer', uc: 'UC-04',
    card: 'Assign a judge and counsel to a case',
    element: <AssignmentPage />,
  },

  // --- Court Clerk ---
  {
    path: '/cases/new', roles: ['CLERK'], title: 'Register New Case', uc: 'UC-02',
    card: 'File a new case with its parties',
    element: <RegisterCasePage />,
  },
  {
    path: '/hearings/new', roles: ['CLERK'], title: 'Schedule Hearing', uc: 'UC-06',
    card: 'Propose a hearing slot for a case',
    element: <ScheduleHearingPage />,
  },
  {
    path: '/hearings/manage', roles: ['CLERK'], title: 'Reschedule / Adjourn Hearing', uc: 'UC-07',
    card: 'Move or adjourn an existing hearing',
    element: <ManageHearingsPage />,
  },

  // --- Judge ---
  {
    path: '/hearings/pending', roles: ['JUDGE'], title: 'Pending Hearings', uc: 'UC-06',
    card: 'Approve hearings proposed by the clerk',
    element: <PendingHearingsPage />,
  },
  {
    path: '/hearings/outcome', roles: ['JUDGE', 'CLERK'], title: 'Record Hearing Outcome', uc: 'UC-09',
    card: 'Record the outcome of a scheduled hearing',
    element: <RecordOutcomePage />,
  },

  // --- Everyone ---
  {
    path: '/my-cases', roles: ALL, title: 'My Cases', uc: 'UC-10 / UC-11',
    card: 'Cases assigned to you or involving you, with next hearing and status',
    element: <MyCasesPage />,
  },
  {
    path: '/cases', roles: ALL, title: 'Search Cases', uc: 'UC-03',
    card: 'Search and open cases you are allowed to see',
    element: <SearchCasesPage />,
  },
  {
    // case detail: status update (UC-05) for CLERK/JUDGE, progress and history (UC-10) for all
    path: '/cases/:id', roles: ALL, title: 'Case Details', uc: 'UC-03 / UC-05 / UC-10',
    element: <CaseDetailPage />,
  },
  {
    path: '/cause-lists', roles: ALL, title: 'Cause List', uc: 'UC-08',
    card: 'Daily cause list (clerks generate and publish)',
    element: <CauseListPage />,
  },
]
