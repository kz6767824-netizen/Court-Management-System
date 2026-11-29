// UC-12 Manage Users & Roles (Administrator): list with role filter, add, edit, change role, deactivate.
import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { usersApi } from '../../api/client'
import type { ProfileFields, Role, UserSummary } from '../../api/types'
import { ROLES } from '../../api/types'
import { useAuth } from '../../auth/AuthContext'
import { ROLE_LABELS } from '../../auth/roles'
import { ErrorBox, SuccessBox } from '../../components/Feedback'

type FieldKey = keyof ProfileFields
interface FieldDef { key: FieldKey; label: string; required: boolean }

/** Profile fields of each role (ARCHITECTURE.md section 3). */
const PROFILE_FIELDS: Record<Role, FieldDef[]> = {
  ADMIN: [{ key: 'adminId', label: 'Admin ID', required: true }],
  CLERK: [{ key: 'employeeId', label: 'Employee ID', required: true }],
  JUDGE: [
    { key: 'judgeNumber', label: 'Judge number', required: true },
    { key: 'designation', label: 'Designation', required: false },
    { key: 'courtroomNo', label: 'Courtroom no.', required: false },
  ],
  LAWYER: [
    { key: 'barNumber', label: 'Bar number', required: true },
    { key: 'chamberAddress', label: 'Chamber address', required: false },
  ],
  LITIGANT: [
    { key: 'litigantNumber', label: 'Litigant number', required: true },
    { key: 'nationalId', label: 'National ID', required: true },
    { key: 'address', label: 'Address', required: false },
  ],
}

type Mode =
  | { kind: 'none' }
  | { kind: 'add' }
  | { kind: 'edit'; user: UserSummary }
  | { kind: 'role'; user: UserSummary }

type ProfileValues = Partial<Record<FieldKey, string>>

/** Only the filled-in fields of this role, trimmed. */
function pickProfile(role: Role, values: ProfileValues): ProfileFields {
  const out: ProfileFields = {}
  for (const f of PROFILE_FIELDS[role]) {
    const v = values[f.key]?.trim()
    if (v) out[f.key] = v
  }
  return out
}

function ProfileInputs({ role, values, onChange, optionalHint }: {
  role: Role
  values: ProfileValues
  onChange: (key: FieldKey, value: string) => void
  optionalHint?: string
}) {
  return (
    <div className="grid-2">
      {PROFILE_FIELDS[role].map((f) => (
        <label key={f.key}>
          {f.label}{f.required && !optionalHint ? ' *' : ''}
          <input
            value={values[f.key] ?? ''}
            onChange={(e) => onChange(f.key, e.target.value)}
            placeholder={optionalHint}
          />
        </label>
      ))}
    </div>
  )
}

export function UsersPage() {
  const { user: me } = useAuth()
  const [filter, setFilter] = useState<Role | ''>('')
  const [users, setUsers] = useState<UserSummary[] | null>(null)
  const [loading, setLoading] = useState(false)
  const [listError, setListError] = useState<unknown>(null)
  const [mode, setMode] = useState<Mode>({ kind: 'none' })
  const [message, setMessage] = useState<string | null>(null)
  const [actionError, setActionError] = useState<unknown>(null)

  const load = useCallback(async (role: Role | '') => {
    setLoading(true)
    setListError(null)
    try {
      setUsers(await usersApi.list(role || undefined))
    } catch (err) {
      setUsers(null)
      setListError(err)
    } finally {
      setLoading(false)
    }
  }, [])

  useEffect(() => { void load(filter) }, [filter, load])

  function done(text: string) {
    setMessage(text)
    setActionError(null)
    setMode({ kind: 'none' })
    void load(filter)
  }

  async function deactivate(u: UserSummary) {
    if (!window.confirm(`Deactivate ${u.displayName} (${u.username})? They will be signed out and cannot log in.`)) return
    setMessage(null)
    setActionError(null)
    try {
      await usersApi.deactivate(u.id)
      done(`${u.displayName} was deactivated.`)
    } catch (err) {
      setActionError(err)
    }
  }

  return (
    <section className="panel">
      <h1>Manage Users &amp; Roles</h1>
      <p className="muted">UC-12: create accounts, update details, change roles and deactivate accounts.</p>

      <div className="row-left">
        <label>
          Role
          <select value={filter} onChange={(e) => setFilter(e.target.value as Role | '')}>
            <option value="">All roles</option>
            {ROLES.map((r) => <option key={r} value={r}>{ROLE_LABELS[r]}</option>)}
          </select>
        </label>
        <button type="button" onClick={() => { setMessage(null); setActionError(null); setMode({ kind: 'add' }) }}>
          + Add user
        </button>
      </div>

      {message && <SuccessBox>{message}</SuccessBox>}
      <ErrorBox error={listError} />
      {mode.kind === 'none' && <ErrorBox error={actionError} />}

      {mode.kind === 'add' && <AddUserForm onCancel={() => setMode({ kind: 'none' })} onDone={done} />}
      {mode.kind === 'edit' && <EditUserForm user={mode.user} onCancel={() => setMode({ kind: 'none' })} onDone={done} />}
      {mode.kind === 'role' && <ChangeRoleForm user={mode.user} onCancel={() => setMode({ kind: 'none' })} onDone={done} />}

      {loading && <p className="muted">Loading…</p>}
      {users && users.length === 0 && !loading && <p className="muted">No users found.</p>}
      {users && users.length > 0 && (
        <div className="table-wrap">
          <table>
            <thead>
              <tr><th>Name</th><th>Username</th><th>Role</th><th>Contact</th><th>Status</th><th></th></tr>
            </thead>
            <tbody>
              {users.map((u) => {
                const isMe = u.id === me?.userId
                return (
                  <tr key={u.id}>
                    <td>{u.displayName}</td>
                    <td>{u.username}</td>
                    <td>{ROLE_LABELS[u.role]}</td>
                    <td>{u.contactNo ?? '-'}</td>
                    <td><span className={u.active ? 'badge badge-disposed' : 'badge'}>{u.active ? 'Active' : 'Inactive'}</span></td>
                    <td>
                      <div className="row-left" style={{ marginTop: 0 }}>
                        <button type="button" className="btn-secondary" onClick={() => { setMessage(null); setActionError(null); setMode({ kind: 'edit', user: u }) }}>Edit</button>
                        <button type="button" className="btn-secondary" disabled={isMe}
                          title={isMe ? 'You cannot change your own role' : undefined}
                          onClick={() => { setMessage(null); setActionError(null); setMode({ kind: 'role', user: u }) }}>Change role</button>
                        <button type="button" className="btn-secondary" disabled={isMe || !u.active}
                          title={isMe ? 'You cannot deactivate your own account' : undefined}
                          onClick={() => void deactivate(u)}>Deactivate</button>
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}

// ---------------------------------------------------------------------------------------------- add

function AddUserForm({ onCancel, onDone }: { onCancel: () => void; onDone: (text: string) => void }) {
  const [username, setUsername] = useState('')
  const [password, setPassword] = useState('')
  const [displayName, setDisplayName] = useState('')
  const [contactNo, setContactNo] = useState('')
  const [role, setRole] = useState<Role>('CLERK')
  const [profile, setProfile] = useState<ProfileValues>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  // UC-12 extension: missing or invalid fields
  function validate(): string | null {
    if (username.trim().length < 3) return 'Username must be at least 3 characters.'
    if (/\s/.test(username.trim())) return 'Username cannot contain spaces.'
    if (password.length < 8) return 'Password must be at least 8 characters.'
    if (!displayName.trim()) return 'Display name is required.'
    for (const f of PROFILE_FIELDS[role]) {
      if (f.required && !profile[f.key]?.trim()) return `${f.label} is required for ${ROLE_LABELS[role]}.`
    }
    return null
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setApiError(null)
    const problem = validate()
    setFormError(problem)
    if (problem) return
    setBusy(true)
    try {
      const created = await usersApi.create({
        username: username.trim(),
        password,
        displayName: displayName.trim(),
        contactNo: contactNo.trim() || undefined,
        role,
        ...pickProfile(role, profile),
      })
      onDone(`User ${created.username} was created as ${ROLE_LABELS[created.role]}.`)
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className="panel">
      <h2>Add user</h2>
      <div className="grid-2">
        <label>Username *<input value={username} onChange={(e) => setUsername(e.target.value)} maxLength={50} autoComplete="off" /></label>
        <label>Password * (min 8 characters)<input type="password" value={password} onChange={(e) => setPassword(e.target.value)} maxLength={72} autoComplete="new-password" /></label>
        <label>Display name *<input value={displayName} onChange={(e) => setDisplayName(e.target.value)} maxLength={100} /></label>
        <label>Contact no.<input value={contactNo} onChange={(e) => setContactNo(e.target.value)} maxLength={30} /></label>
      </div>
      <label>
        Role *
        <select value={role} onChange={(e) => { setRole(e.target.value as Role); setProfile({}) }}>
          {ROLES.map((r) => <option key={r} value={r}>{ROLE_LABELS[r]}</option>)}
        </select>
      </label>
      <ProfileInputs role={role} values={profile} onChange={(k, v) => setProfile((p) => ({ ...p, [k]: v }))} />
      {formError && <p className="error" role="alert">{formError}</p>}
      <ErrorBox error={apiError} />
      <div className="row-left">
        <button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Create user'}</button>
        <button type="button" className="btn-secondary" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  )
}

// ---------------------------------------------------------------------------------------------- edit

function EditUserForm({ user, onCancel, onDone }: { user: UserSummary; onCancel: () => void; onDone: (text: string) => void }) {
  const [displayName, setDisplayName] = useState(user.displayName)
  const [contactNo, setContactNo] = useState(user.contactNo ?? '')
  const [password, setPassword] = useState('')
  const [profile, setProfile] = useState<ProfileValues>({})
  const [formError, setFormError] = useState<string | null>(null)
  const [apiError, setApiError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setApiError(null)
    if (!displayName.trim()) { setFormError('Display name is required.'); return }
    if (password && password.length < 8) { setFormError('A new password must be at least 8 characters.'); return }
    setFormError(null)
    setBusy(true)
    try {
      // The server only changes what is sent; the profile fields are sent only when filled in.
      await usersApi.update(user.id, {
        displayName: displayName.trim(),
        contactNo: contactNo.trim(),
        password: password || undefined,
        ...pickProfile(user.role, profile),
      })
      onDone(`User ${user.username} was updated.`)
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className="panel">
      <h2>Edit {user.username} <span className="muted">({ROLE_LABELS[user.role]})</span></h2>
      <div className="grid-2">
        <label>Display name *<input value={displayName} onChange={(e) => setDisplayName(e.target.value)} maxLength={100} /></label>
        <label>Contact no.<input value={contactNo} onChange={(e) => setContactNo(e.target.value)} maxLength={30} /></label>
      </div>
      <label>
        New password (leave empty to keep the current one)
        <input type="password" value={password} onChange={(e) => setPassword(e.target.value)} maxLength={72} autoComplete="new-password" />
      </label>
      <ProfileInputs role={user.role} values={profile} onChange={(k, v) => setProfile((p) => ({ ...p, [k]: v }))}
        optionalHint="Leave empty to keep the current value" />
      {formError && <p className="error" role="alert">{formError}</p>}
      <ErrorBox error={apiError} />
      <div className="row-left">
        <button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Save changes'}</button>
        <button type="button" className="btn-secondary" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  )
}

// ---------------------------------------------------------------------------------------- change role

function ChangeRoleForm({ user, onCancel, onDone }: { user: UserSummary; onCancel: () => void; onDone: (text: string) => void }) {
  const choices = ROLES.filter((r) => r !== user.role)
  const [role, setRole] = useState<Role>(choices[0])
  const [profile, setProfile] = useState<ProfileValues>({})
  const [apiError, setApiError] = useState<unknown>(null)
  const [busy, setBusy] = useState(false)

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setApiError(null)
    setBusy(true)
    try {
      // Profile fields are needed only if the user never held the new role (the server says so with a 422).
      await usersApi.changeRole(user.id, role, pickProfile(role, profile))
      onDone(`${user.username} is now ${ROLE_LABELS[role]}. They must log in again.`)
    } catch (err) {
      setApiError(err)
    } finally {
      setBusy(false)
    }
  }

  return (
    <form onSubmit={onSubmit} noValidate className="panel">
      <h2>Change role of {user.username} <span className="muted">(now {ROLE_LABELS[user.role]})</span></h2>
      <p className="muted">
        The old profile is kept. Fill in the profile fields only if this user has never held the new role.
        A judge with a current case, a lawyer with current counsel, or a litigant who is a party cannot change role.
      </p>
      <label>
        New role
        <select value={role} onChange={(e) => { setRole(e.target.value as Role); setProfile({}) }}>
          {choices.map((r) => <option key={r} value={r}>{ROLE_LABELS[r]}</option>)}
        </select>
      </label>
      <ProfileInputs role={role} values={profile} onChange={(k, v) => setProfile((p) => ({ ...p, [k]: v }))} />
      <ErrorBox error={apiError} />
      <div className="row-left">
        <button type="submit" disabled={busy}>{busy ? 'Saving…' : 'Change role'}</button>
        <button type="button" className="btn-secondary" onClick={onCancel}>Cancel</button>
      </div>
    </form>
  )
}
