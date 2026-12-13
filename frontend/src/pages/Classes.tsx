import { useState } from 'react'
import { ApiError, api } from '../api'
import type { AcademicYearView, SchoolClassView, UserView } from '../api'
import { useAuth } from '../auth'
import { useLoad } from '../components/useLoad'
import { Card, Empty, Field, Loading, Message, Modal, PageHead } from '../components/ui'

export default function Classes() {
  const { is } = useAuth()
  const canEdit = is('SCHOOL_ADMIN')
  const [adding, setAdding] = useState(false)
  const [banner, setBanner] = useState('')

  const classes = useLoad<SchoolClassView[]>(() => api.get<SchoolClassView[]>('/api/classes'), [])
  const teachers = useLoad<UserView[]>(
    () => (canEdit ? api.get<UserView[]>('/api/users?role=TEACHER') : Promise.resolve([])),
    [canEdit],
  )

  async function assign(classId: number, teacherUserId: string) {
    setBanner('')
    try {
      const suffix = teacherUserId ? `?teacherUserId=${teacherUserId}` : ''
      await api.post(`/api/classes/${classId}/teacher${suffix}`)
      classes.reload()
    } catch (cause) {
      setBanner(cause instanceof ApiError ? cause.message : 'Could not change the class teacher')
    }
  }

  const rows = classes.data ?? []

  return (
    <>
      <PageHead
        title="Classes"
        blurb={
          canEdit
            ? 'Set up each class and say who takes the register for it.'
            : 'The classes you are the class teacher of.'
        }
      />

      <Message kind="bad">{banner}</Message>

      {canEdit && (
        <div className="page-actions">
          <button className="btn-primary" onClick={() => setAdding(true)}>
            Add a class
          </button>
        </div>
      )}

      {classes.busy ? (
        <Loading what="Loading classes" />
      ) : classes.error ? (
        <Message kind="bad">{classes.error}</Message>
      ) : rows.length === 0 ? (
        <Card>
          <Empty mark="▥">
            {canEdit ? 'No classes yet. Add your first one above.' : 'You are not the class teacher of any class yet.'}
          </Empty>
        </Card>
      ) : (
        <div className="table-wrap">
          <table>
            <thead>
              <tr>
                <th>Class</th>
                <th className="num">Students</th>
                <th>Class teacher</th>
              </tr>
            </thead>
            <tbody>
              {rows.map((sc) => (
                <tr key={sc.id}>
                  <td>{sc.label}</td>
                  <td className="num">{sc.studentCount}</td>
                  <td>
                    {canEdit ? (
                      <select
                        value={sc.teacherUserId ? String(sc.teacherUserId) : ''}
                        onChange={(event) => assign(sc.id, event.target.value)}
                        style={{ maxWidth: 230 }}
                      >
                        <option value="">Nobody yet</option>
                        {teachers.data?.map((teacher) => (
                          <option key={teacher.id} value={teacher.id}>
                            {teacher.fullName}
                          </option>
                        ))}
                      </select>
                    ) : (
                      (sc.teacherName ?? <span className="muted">Nobody yet</span>)
                    )}
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}

      {adding && (
        <ClassForm
          teachers={teachers.data ?? []}
          onClose={() => setAdding(false)}
          onSaved={() => {
            setAdding(false)
            classes.reload()
          }}
        />
      )}
    </>
  )
}

function ClassForm({
  teachers,
  onClose,
  onSaved,
}: {
  teachers: UserView[]
  onClose: () => void
  onSaved: () => void
}) {
  const [name, setName] = useState('')
  const [section, setSection] = useState('A')
  const [teacherUserId, setTeacherUserId] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const years = useLoad<AcademicYearView[]>(() => api.get<AcademicYearView[]>('/api/academic-years'), [])
  const currentYear = years.data?.find((year) => year.current) ?? years.data?.[0]

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.post('/api/classes', {
        name,
        section,
        academicYearId: currentYear?.id ?? null,
        teacherUserId: teacherUserId ? Number(teacherUserId) : null,
      })
      onSaved()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not save the class')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Add a class"
      subtitle={currentYear ? `For the ${currentYear.name} year` : 'No academic year is set up yet'}
      onClose={onClose}
    >
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>
        <div className="form-grid">
          <Field label="Class" note="For example: Class 5">
            <input value={name} onChange={(event) => setName(event.target.value)} required autoFocus />
          </Field>
          <Field label="Section" note="For example: A">
            <input value={section} onChange={(event) => setSection(event.target.value)} />
          </Field>
        </div>
        <Field label="Class teacher">
          <select value={teacherUserId} onChange={(event) => setTeacherUserId(event.target.value)}>
            <option value="">Decide later</option>
            {teachers.map((teacher) => (
              <option key={teacher.id} value={teacher.id}>
                {teacher.fullName}
              </option>
            ))}
          </select>
        </Field>
        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Saving…' : 'Add class'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
