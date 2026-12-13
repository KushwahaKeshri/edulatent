import { useState } from 'react'
import { ApiError, api } from '../api'
import { useLoad } from '../components/useLoad'
import { Badge, Card, Empty, Field, Loading, Message, Modal, PageHead } from '../components/ui'

interface SchoolView {
  id: number
  name: string
  code: string
  address: string | null
  phone: string | null
  active: boolean
  studentCount: number
}

export default function Schools() {
  const [adding, setAdding] = useState(false)
  const [banner, setBanner] = useState<{ kind: 'good' | 'bad'; text: string } | null>(null)
  const schools = useLoad<SchoolView[]>(() => api.get<SchoolView[]>('/api/schools'), [])

  const rows = schools.data ?? []

  return (
    <>
      <PageHead
        title="Schools"
        blurb="Every school using EduTenant. Each one's data is sealed off from the others."
      />

      {banner && <Message kind={banner.kind}>{banner.text}</Message>}

      <div className="page-actions">
        <button className="btn-primary" onClick={() => setAdding(true)}>
          Enrol a school
        </button>
      </div>

      {schools.busy ? (
        <Loading what="Loading schools" />
      ) : schools.error ? (
        <Message kind="bad">{schools.error}</Message>
      ) : rows.length === 0 ? (
        <Card>
          <Empty mark="▣">No schools yet. Enrol your first one.</Empty>
        </Card>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>School</th>
                <th>Code</th>
                <th className="num">Students</th>
                <th>Contact</th>
                <th>State</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((school) => (
                <tr key={school.id}>
                  <td>
                    {school.name}
                    {school.address && <span className="row-sub">{school.address}</span>}
                  </td>
                  <td className="muted">{school.code}</td>
                  <td className="num">{school.studentCount}</td>
                  <td className="muted">{school.phone ?? '—'}</td>
                  <td>
                    <Badge tone={school.active ? 'good' : 'bad'}>
                      {school.active ? 'Active' : 'Switched off'}
                    </Badge>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {adding && (
        <EnrolSchool
          onClose={() => setAdding(false)}
          onSaved={(email, password) => {
            setAdding(false)
            schools.reload()
            setBanner({
              kind: 'good',
              text: `School enrolled. Their office signs in as ${email} with the password ${password}.`,
            })
          }}
        />
      )}
    </>
  )
}

function EnrolSchool({
  onClose,
  onSaved,
}: {
  onClose: () => void
  onSaved: (email: string, password: string) => void
}) {
  const [name, setName] = useState('')
  const [code, setCode] = useState('')
  const [address, setAddress] = useState('')
  const [phone, setPhone] = useState('')
  const [adminName, setAdminName] = useState('')
  const [adminEmail, setAdminEmail] = useState('')
  const [adminPassword, setAdminPassword] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.post('/api/schools', {
        name,
        code,
        address: address || null,
        phone: phone || null,
        adminName,
        adminEmail,
        adminPassword,
      })
      onSaved(adminEmail, adminPassword)
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not enrol the school')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Enrol a school"
      subtitle="This also creates their first office account, which is how they get in."
      onClose={onClose}
    >
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>

        <div className="form-grid">
          <Field label="School name">
            <input value={name} onChange={(event) => setName(event.target.value)} required autoFocus />
          </Field>
          <Field label="Short code" note="A few letters, used on bills. For example SPS.">
            <input value={code} onChange={(event) => setCode(event.target.value.toUpperCase())} required />
          </Field>
          <Field label="Address">
            <input value={address} onChange={(event) => setAddress(event.target.value)} />
          </Field>
          <Field label="Phone">
            <input value={phone} onChange={(event) => setPhone(event.target.value)} />
          </Field>
        </div>

        <h3 style={{ margin: '14px 0 10px' }}>Their first office account</h3>
        <div className="form-grid">
          <Field label="Name">
            <input value={adminName} onChange={(event) => setAdminName(event.target.value)} required />
          </Field>
          <Field label="Email">
            <input
              type="email"
              value={adminEmail}
              onChange={(event) => setAdminEmail(event.target.value)}
              required
            />
          </Field>
          <Field label="First password" note="At least 8 characters.">
            <input
              value={adminPassword}
              onChange={(event) => setAdminPassword(event.target.value)}
              required
              minLength={8}
            />
          </Field>
        </div>

        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Enrolling…' : 'Enrol school'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
