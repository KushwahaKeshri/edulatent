import { useRef, useState } from 'react'
import { ApiError, api } from '../api'
import type { ImportResult, SchoolClassView, StudentView } from '../api'
import { useAuth } from '../auth'
import { useLoad } from '../components/useLoad'
import { Badge, Card, Empty, Field, Loading, Message, Modal, PageHead, prettyDate } from '../components/ui'

interface Draft {
  fullName: string
  admissionNo: string
  rollNo: string
  gender: string
  dateOfBirth: string
  guardianName: string
  guardianPhone: string
  classId: string
}

const BLANK: Draft = {
  fullName: '',
  admissionNo: '',
  rollNo: '',
  gender: '',
  dateOfBirth: '',
  guardianName: '',
  guardianPhone: '',
  classId: '',
}

export default function Students() {
  const { is } = useAuth()
  const canEdit = is('SCHOOL_ADMIN')

  const [classFilter, setClassFilter] = useState('')
  const [editing, setEditing] = useState<StudentView | null>(null)
  const [adding, setAdding] = useState(false)
  const [importResult, setImportResult] = useState<ImportResult | null>(null)
  const [banner, setBanner] = useState('')
  const fileInput = useRef<HTMLInputElement>(null)

  const classes = useLoad<SchoolClassView[]>(() => api.get<SchoolClassView[]>('/api/classes'), [])
  const students = useLoad<StudentView[]>(
    () => api.get<StudentView[]>(`/api/students${classFilter ? `?classId=${classFilter}` : ''}`),
    [classFilter],
  )

  async function upload(file: File) {
    setBanner('')
    try {
      const result = await api.upload<ImportResult>('/api/students/import', file)
      setImportResult(result)
      students.reload()
    } catch (cause) {
      setBanner(cause instanceof ApiError ? cause.message : 'The file could not be read')
    }
    if (fileInput.current) fileInput.current.value = ''
  }

  const rows = students.data ?? []

  return (
    <>
      <PageHead
        title="Students"
        blurb={
          canEdit
            ? 'Everyone on the roll. Add them one at a time, or bring in a whole class from a spreadsheet.'
            : is('TEACHER')
              ? 'The children in the classes you teach.'
              : 'Your children.'
        }
      />

      <Message kind="bad">{banner}</Message>

      <div className="page-actions">
        {(classes.data?.length ?? 0) > 0 && (
          <select
            value={classFilter}
            onChange={(event) => setClassFilter(event.target.value)}
            style={{ width: 'auto', minWidth: 170 }}
          >
            <option value="">All classes</option>
            {classes.data?.map((sc) => (
              <option key={sc.id} value={sc.id}>
                {sc.label}
              </option>
            ))}
          </select>
        )}
        {canEdit && (
          <>
            <button className="btn-primary" onClick={() => setAdding(true)}>
              Add a student
            </button>
            <button onClick={() => fileInput.current?.click()}>Import from a spreadsheet</button>
            <input
              ref={fileInput}
              type="file"
              accept=".csv,text/csv"
              hidden
              onChange={(event) => {
                const file = event.target.files?.[0]
                if (file) upload(file)
              }}
            />
          </>
        )}
      </div>

      {canEdit && (
        <Message kind="info">
          The spreadsheet needs these columns, in this order: full name, admission no, roll no, gender, date of
          birth (as 2015-04-12), guardian name, guardian phone, class. A first row of headings is fine.
        </Message>
      )}

      {students.busy ? (
        <Loading what="Loading students" />
      ) : students.error ? (
        <Message kind="bad">{students.error}</Message>
      ) : rows.length === 0 ? (
        <Card>
          <Empty mark="☰">No students here yet.</Empty>
        </Card>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Name</th>
                <th>Class</th>
                <th>Roll</th>
                <th>Admission no</th>
                <th>Guardian</th>
                {canEdit && <th />}
              </tr>
            </thead>
            <tbody>
              {rows.map((student) => (
                <tr key={student.id}>
                  <td>
                    {student.fullName}
                    {!student.active && (
                      <>
                        {' '}
                        <Badge tone="bad">Off the roll</Badge>
                      </>
                    )}
                    {student.dateOfBirth && (
                      <span className="row-sub">Born {prettyDate(student.dateOfBirth)}</span>
                    )}
                  </td>
                  <td>{student.className ?? <span className="muted">Not assigned</span>}</td>
                  <td className="muted">{student.rollNo ?? '—'}</td>
                  <td className="muted">{student.admissionNo ?? '—'}</td>
                  <td>
                    {student.guardianName ?? <span className="muted">—</span>}
                    {student.guardianPhone && <span className="row-sub">{student.guardianPhone}</span>}
                  </td>
                  {canEdit && (
                    <td>
                      <button className="btn-sm" onClick={() => setEditing(student)}>
                        Edit
                      </button>
                    </td>
                  )}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {(adding || editing) && (
        <StudentForm
          student={editing}
          classes={classes.data ?? []}
          onClose={() => {
            setAdding(false)
            setEditing(null)
          }}
          onSaved={() => {
            setAdding(false)
            setEditing(null)
            students.reload()
            classes.reload()
          }}
        />
      )}

      {importResult && (
        <Modal
          title="Import finished"
          subtitle={`${importResult.imported} added, ${importResult.skipped} skipped out of ${importResult.totalRows} rows`}
          onClose={() => setImportResult(null)}
        >
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Row</th>
                  <th>Name</th>
                  <th>What happened</th>
                </tr>
              </thead>
              <tbody>
                {importResult.rows.map((row) => (
                  <tr key={row.line}>
                    <td className="muted">{row.line}</td>
                    <td>{row.fullName || <span className="muted">(blank)</span>}</td>
                    <td>
                      <Badge tone={row.imported ? 'good' : 'bad'}>{row.message}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Modal>
      )}
    </>
  )
}

function StudentForm({
  student,
  classes,
  onClose,
  onSaved,
}: {
  student: StudentView | null
  classes: SchoolClassView[]
  onClose: () => void
  onSaved: () => void
}) {
  const [draft, setDraft] = useState<Draft>(
    student
      ? {
          fullName: student.fullName,
          admissionNo: student.admissionNo ?? '',
          rollNo: student.rollNo ?? '',
          gender: student.gender ?? '',
          dateOfBirth: student.dateOfBirth ?? '',
          guardianName: student.guardianName ?? '',
          guardianPhone: student.guardianPhone ?? '',
          classId: student.classId ? String(student.classId) : '',
        }
      : BLANK,
  )
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  function set<K extends keyof Draft>(key: K, value: string) {
    setDraft((old) => ({ ...old, [key]: value }))
  }

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    const body = {
      fullName: draft.fullName,
      admissionNo: draft.admissionNo || null,
      rollNo: draft.rollNo || null,
      gender: draft.gender || null,
      dateOfBirth: draft.dateOfBirth || null,
      guardianName: draft.guardianName || null,
      guardianPhone: draft.guardianPhone || null,
      classId: draft.classId ? Number(draft.classId) : null,
    }
    try {
      if (student) await api.put(`/api/students/${student.id}`, body)
      else await api.post('/api/students', body)
      onSaved()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not save')
    } finally {
      setBusy(false)
    }
  }

  async function takeOffRoll() {
    if (!student) return
    setBusy(true)
    try {
      await api.post(`/api/students/${student.id}/active?value=${!student.active}`)
      onSaved()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not change this')
      setBusy(false)
    }
  }

  return (
    <Modal
      title={student ? student.fullName : 'Add a student'}
      subtitle={student ? 'Change anything and save.' : 'Only the name is needed to start.'}
      onClose={onClose}
    >
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>

        <Field label="Full name">
          <input value={draft.fullName} onChange={(e) => set('fullName', e.target.value)} required autoFocus />
        </Field>

        <div className="form-grid">
          <Field label="Class">
            <select value={draft.classId} onChange={(e) => set('classId', e.target.value)}>
              <option value="">Not assigned</option>
              {classes.map((sc) => (
                <option key={sc.id} value={sc.id}>
                  {sc.label}
                </option>
              ))}
            </select>
          </Field>
          <Field label="Roll number">
            <input value={draft.rollNo} onChange={(e) => set('rollNo', e.target.value)} />
          </Field>
          <Field label="Admission number">
            <input value={draft.admissionNo} onChange={(e) => set('admissionNo', e.target.value)} />
          </Field>
          <Field label="Gender">
            <select value={draft.gender} onChange={(e) => set('gender', e.target.value)}>
              <option value="">Not stated</option>
              <option value="F">Girl</option>
              <option value="M">Boy</option>
              <option value="O">Other</option>
            </select>
          </Field>
          <Field label="Date of birth">
            <input type="date" value={draft.dateOfBirth} onChange={(e) => set('dateOfBirth', e.target.value)} />
          </Field>
          <Field label="Guardian name">
            <input value={draft.guardianName} onChange={(e) => set('guardianName', e.target.value)} />
          </Field>
          <Field label="Guardian phone">
            <input value={draft.guardianPhone} onChange={(e) => set('guardianPhone', e.target.value)} />
          </Field>
        </div>

        <div className="form-foot">
          {student && (
            <button type="button" className="btn-danger" onClick={takeOffRoll} disabled={busy}>
              {student.active ? 'Take off the roll' : 'Put back on the roll'}
            </button>
          )}
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Saving…' : 'Save'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
