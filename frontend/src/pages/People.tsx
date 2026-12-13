import { useState } from 'react'
import { ApiError, api } from '../api'
import type { Role, StudentView, UserView } from '../api'
import { useLoad } from '../components/useLoad'
import { Badge, Card, Empty, Field, Loading, Message, Modal, PageHead, titleCase } from '../components/ui'

export default function People() {
  const [adding, setAdding] = useState<Role | null>(null)
  const [linking, setLinking] = useState<UserView | null>(null)
  const [resetting, setResetting] = useState<UserView | null>(null)
  const [banner, setBanner] = useState<{ kind: 'good' | 'bad'; text: string } | null>(null)

  const users = useLoad<UserView[]>(() => api.get<UserView[]>('/api/users'), [])
  const students = useLoad<StudentView[]>(() => api.get<StudentView[]>('/api/students'), [])

  const nameOf = (studentId: number) =>
    students.data?.find((student) => student.id === studentId)?.fullName ?? `#${studentId}`

  async function toggle(user: UserView) {
    setBanner(null)
    try {
      await api.post(`/api/users/${user.id}/active?value=${!user.active}`)
      users.reload()
    } catch (cause) {
      setBanner({ kind: 'bad', text: cause instanceof ApiError ? cause.message : 'Could not change the account' })
    }
  }

  const rows = users.data ?? []
  const staff = rows.filter((user) => user.role !== 'PARENT')
  const parents = rows.filter((user) => user.role === 'PARENT')

  return (
    <>
      <PageHead
        title="Staff & parents"
        blurb="Accounts for this school. A parent only ever sees the children linked to them."
      />

      {banner && <Message kind={banner.kind}>{banner.text}</Message>}

      <div className="page-actions">
        <button className="btn-primary" onClick={() => setAdding('TEACHER')}>
          Add a teacher
        </button>
        <button onClick={() => setAdding('PARENT')}>Add a parent</button>
        <button onClick={() => setAdding('SCHOOL_ADMIN')}>Add an office account</button>
      </div>

      {users.busy ? (
        <Loading what="Loading accounts" />
      ) : users.error ? (
        <Message kind="bad">{users.error}</Message>
      ) : (
        <>
          <Card title="Staff" subtitle={`${staff.length} account${staff.length === 1 ? '' : 's'}`}>
            {staff.length === 0 ? (
              <Empty>No staff accounts yet.</Empty>
            ) : (
              <PeopleTable rows={staff} onToggle={toggle} onReset={setResetting} />
            )}
          </Card>

          <Card title="Parents" subtitle={`${parents.length} account${parents.length === 1 ? '' : 's'}`}>
            {parents.length === 0 ? (
              <Empty>No parent accounts yet.</Empty>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Name</th>
                      <th>Email</th>
                      <th>Children</th>
                      <th />
                    </tr>
                  </thead>
                  <tbody>
                    {parents.map((user) => (
                      <tr key={user.id}>
                        <td>
                          {user.fullName}
                          {!user.active && (
                            <>
                              {' '}
                              <Badge tone="bad">Switched off</Badge>
                            </>
                          )}
                        </td>
                        <td className="muted">{user.email}</td>
                        <td>
                          {user.linkedStudentIds.length === 0 ? (
                            <span className="muted">None linked</span>
                          ) : (
                            <div className="mark-row">
                              {user.linkedStudentIds.map((id) => (
                                <Badge key={id} tone="brand">
                                  {nameOf(id)}
                                </Badge>
                              ))}
                            </div>
                          )}
                        </td>
                        <td>
                          <div className="mark-row">
                            <button className="btn-sm" onClick={() => setLinking(user)}>
                              Children
                            </button>
                            <button className="btn-sm" onClick={() => setResetting(user)}>
                              Password
                            </button>
                            <button className="btn-quiet btn-sm" onClick={() => toggle(user)}>
                              {user.active ? 'Switch off' : 'Switch on'}
                            </button>
                          </div>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </Card>
        </>
      )}

      {adding && (
        <AddPerson
          role={adding}
          students={students.data ?? []}
          onClose={() => setAdding(null)}
          onSaved={(email, password) => {
            setAdding(null)
            users.reload()
            setBanner({
              kind: 'good',
              text: `Account created for ${email}. Give them this first password to sign in with: ${password}`,
            })
          }}
        />
      )}

      {linking && (
        <LinkChildren
          parent={linking}
          students={students.data ?? []}
          onClose={() => setLinking(null)}
          onChanged={() => {
            users.reload()
          }}
        />
      )}

      {resetting && (
        <ResetPassword
          user={resetting}
          onClose={() => setResetting(null)}
          onDone={(password) => {
            setResetting(null)
            setBanner({ kind: 'good', text: `New password set. Give it to them: ${password}` })
          }}
        />
      )}
    </>
  )
}

function PeopleTable({
  rows,
  onToggle,
  onReset,
}: {
  rows: UserView[]
  onToggle: (user: UserView) => void
  onReset: (user: UserView) => void
}) {
  return (
    <div className="table-wrap">
      <table>
        <thead>
          <tr>
            <th>Name</th>
            <th>Email</th>
            <th>Role</th>
            <th />
          </tr>
        </thead>
        <tbody>
          {rows.map((user) => (
            <tr key={user.id}>
              <td>
                {user.fullName}
                {!user.active && (
                  <>
                    {' '}
                    <Badge tone="bad">Switched off</Badge>
                  </>
                )}
                {user.phone && <span className="row-sub">{user.phone}</span>}
              </td>
              <td className="muted">{user.email}</td>
              <td>
                <Badge tone={user.role === 'SCHOOL_ADMIN' ? 'brand' : 'plain'}>{titleCase(user.role)}</Badge>
              </td>
              <td>
                <div className="mark-row">
                  <button className="btn-sm" onClick={() => onReset(user)}>
                    Password
                  </button>
                  <button className="btn-quiet btn-sm" onClick={() => onToggle(user)}>
                    {user.active ? 'Switch off' : 'Switch on'}
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

const LABELS: Record<string, string> = {
  TEACHER: 'Add a teacher',
  PARENT: 'Add a parent',
  SCHOOL_ADMIN: 'Add an office account',
}

function AddPerson({
  role,
  students,
  onClose,
  onSaved,
}: {
  role: Role
  students: StudentView[]
  onClose: () => void
  onSaved: (email: string, password: string) => void
}) {
  const [fullName, setFullName] = useState('')
  const [email, setEmail] = useState('')
  const [phone, setPhone] = useState('')
  const [password, setPassword] = useState(suggestPassword())
  const [children, setChildren] = useState<number[]>([])
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.post('/api/users', {
        fullName,
        email,
        phone: phone || null,
        role,
        password,
        studentIds: role === 'PARENT' ? children : [],
      })
      onSaved(email, password)
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not create the account')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={LABELS[role] ?? 'Add an account'}
      subtitle="They sign in with their email and the first password you set here."
      onClose={onClose}
    >
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>

        <div className="form-grid">
          <Field label="Full name">
            <input value={fullName} onChange={(event) => setFullName(event.target.value)} required autoFocus />
          </Field>
          <Field label="Email">
            <input type="email" value={email} onChange={(event) => setEmail(event.target.value)} required />
          </Field>
          <Field label="Phone">
            <input value={phone} onChange={(event) => setPhone(event.target.value)} />
          </Field>
          <Field label="First password" note="At least 8 characters. They can be told to change it later.">
            <input value={password} onChange={(event) => setPassword(event.target.value)} required minLength={8} />
          </Field>
        </div>

        {role === 'PARENT' && (
          <Field label="Link their children" note="Only these children's records will ever be visible to them.">
            <div className="stack" style={{ gap: 6, maxHeight: 190, overflowY: 'auto' }}>
              {students.length === 0 ? (
                <span className="muted small">No students on the roll yet.</span>
              ) : (
                students.map((student) => (
                  <label key={student.id} style={{ display: 'flex', gap: 8, alignItems: 'center', fontWeight: 400 }}>
                    <input
                      type="checkbox"
                      style={{ width: 'auto' }}
                      checked={children.includes(student.id)}
                      onChange={(event) =>
                        setChildren((old) =>
                          event.target.checked ? [...old, student.id] : old.filter((id) => id !== student.id),
                        )
                      }
                    />
                    <span style={{ flex: 1 }}>{student.fullName}</span>
                    <span className="muted small">{student.className ?? '—'}</span>
                  </label>
                ))
              )}
            </div>
          </Field>
        )}

        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Creating…' : 'Create account'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

function LinkChildren({
  parent,
  students,
  onClose,
  onChanged,
}: {
  parent: UserView
  students: StudentView[]
  onClose: () => void
  onChanged: () => void
}) {
  const [linked, setLinked] = useState<number[]>(parent.linkedStudentIds)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function change(studentId: number, shouldLink: boolean) {
    setBusy(true)
    setError('')
    try {
      if (shouldLink) {
        await api.post('/api/students/parent-links', { parentUserId: parent.id, studentId })
        setLinked((old) => [...old, studentId])
      } else {
        await api.del(`/api/students/parent-links?parentUserId=${parent.id}&studentId=${studentId}`)
        setLinked((old) => old.filter((id) => id !== studentId))
      }
      onChanged()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not change the link')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title={`${parent.fullName}'s children`}
      subtitle="Tick a child to let this parent see their attendance, fees and notices."
      onClose={onClose}
    >
      <Message kind="bad">{error}</Message>
      <div className="stack" style={{ gap: 6 }}>
        {students.map((student) => (
          <label key={student.id} style={{ display: 'flex', gap: 8, alignItems: 'center', fontWeight: 400 }}>
            <input
              type="checkbox"
              style={{ width: 'auto' }}
              disabled={busy}
              checked={linked.includes(student.id)}
              onChange={(event) => change(student.id, event.target.checked)}
            />
            <span style={{ flex: 1 }}>{student.fullName}</span>
            <span className="muted small">{student.className ?? '—'}</span>
          </label>
        ))}
      </div>
      <div className="form-foot">
        <button className="btn-primary" onClick={onClose}>
          Done
        </button>
      </div>
    </Modal>
  )
}

function ResetPassword({
  user,
  onClose,
  onDone,
}: {
  user: UserView
  onClose: () => void
  onDone: (password: string) => void
}) {
  const [password, setPassword] = useState(suggestPassword())
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.post(`/api/users/${user.id}/password`, { newPassword: password })
      onDone(password)
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not set the password')
      setBusy(false)
    }
  }

  return (
    <Modal title={`New password for ${user.fullName}`} subtitle={user.email} onClose={onClose}>
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>
        <Field label="New password" note="At least 8 characters.">
          <input value={password} onChange={(event) => setPassword(event.target.value)} required minLength={8} />
        </Field>
        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Saving…' : 'Set password'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

/** A readable first password the office can read out over the phone. */
function suggestPassword(): string {
  const words = ['Lotus', 'Mango', 'River', 'Tiger', 'Peacock', 'Jasmine', 'Monsoon', 'Banyan']
  const word = words[Math.floor(Math.random() * words.length)]
  const number = 1000 + Math.floor(Math.random() * 9000)
  return `${word}@${number}`
}
