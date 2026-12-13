import { useEffect, useMemo, useState } from 'react'
import { ApiError, api } from '../api'
import type { SchoolClassView, Sheet, StudentHistory, StudentView } from '../api'
import { useAuth } from '../auth'
import { useLoad } from '../components/useLoad'
import {
  AttendanceBar,
  Badge,
  Card,
  Empty,
  Field,
  Loading,
  Message,
  PageHead,
  prettyDate,
  statusTone,
  titleCase,
  todayLocal,
} from '../components/ui'

const CHOICES = [
  { value: 'PRESENT', label: 'Present', cls: '' },
  { value: 'ABSENT', label: 'Absent', cls: 'is-absent' },
  { value: 'LATE', label: 'Late', cls: 'is-late' },
  { value: 'LEAVE', label: 'Leave', cls: 'is-leave' },
]

export default function Attendance() {
  const { is } = useAuth()
  return is('PARENT') ? <ParentAttendance /> : <ClassRegister />
}

function ClassRegister() {
  const [classId, setClassId] = useState('')
  const [onDate, setOnDate] = useState(todayLocal())
  const [marks, setMarks] = useState<Record<number, string>>({})
  const [banner, setBanner] = useState<{ kind: 'good' | 'bad'; text: string } | null>(null)
  const [saving, setSaving] = useState(false)

  const classes = useLoad<SchoolClassView[]>(() => api.get<SchoolClassView[]>('/api/classes'), [])

  useEffect(() => {
    if (!classId && classes.data && classes.data.length > 0) {
      setClassId(String(classes.data[0].id))
    }
  }, [classes.data, classId])

  const sheet = useLoad<Sheet | null>(
    () =>
      classId
        ? api.get<Sheet>(`/api/attendance/sheet?classId=${classId}&onDate=${onDate}`)
        : Promise.resolve(null),
    [classId, onDate],
  )

  // Start from whatever is already marked, so a correction only changes what you touch.
  // The banner is deliberately left alone here: saving reloads the sheet, and clearing
  // it at this point would wipe the "Attendance saved" confirmation the moment it appeared.
  useEffect(() => {
    if (!sheet.data) return
    const starting: Record<number, string> = {}
    for (const row of sheet.data.rows) {
      starting[row.studentId] = row.status ?? 'PRESENT'
    }
    setMarks(starting)
  }, [sheet.data])

  // Moving to another class or another day is a fresh start, so the old message goes.
  useEffect(() => {
    setBanner(null)
  }, [classId, onDate])

  const counts = useMemo(() => {
    const tally = { PRESENT: 0, ABSENT: 0, LATE: 0, LEAVE: 0 } as Record<string, number>
    for (const value of Object.values(marks)) tally[value] = (tally[value] ?? 0) + 1
    return tally
  }, [marks])

  async function save() {
    if (!sheet.data) return
    setSaving(true)
    setBanner(null)
    try {
      await api.post('/api/attendance/mark', {
        classId: Number(classId),
        onDate,
        entries: sheet.data.rows.map((row) => ({
          studentId: row.studentId,
          status: marks[row.studentId] ?? 'PRESENT',
          remark: null,
        })),
      })
      setBanner({ kind: 'good', text: 'Attendance saved.' })
      sheet.reload()
    } catch (cause) {
      setBanner({
        kind: 'bad',
        text: cause instanceof ApiError ? cause.message : 'Could not save attendance',
      })
    } finally {
      setSaving(false)
    }
  }

  function setAll(status: string) {
    if (!sheet.data) return
    const next: Record<number, string> = {}
    for (const row of sheet.data.rows) next[row.studentId] = status
    setMarks(next)
  }

  return (
    <>
      <PageHead title="Attendance" blurb="Pick a class and a day, mark the register, and save." />

      {(classes.data?.length ?? 0) > 0 && (
        <div className="page-actions">
          <select value={classId} onChange={(event) => setClassId(event.target.value)} style={{ width: 'auto', minWidth: 170 }}>
            {(classes.data ?? []).map((sc) => (
              <option key={sc.id} value={sc.id}>
                {sc.label}
              </option>
            ))}
          </select>
          <input
            type="date"
            value={onDate}
            max={todayLocal()}
            onChange={(event) => setOnDate(event.target.value)}
            style={{ width: 'auto' }}
          />
          <button className="btn-sm" onClick={() => setAll('PRESENT')}>
            Mark everyone present
          </button>
        </div>
      )}

      {banner && <Message kind={banner.kind}>{banner.text}</Message>}

      {classes.busy ? (
        <Loading what="Loading your classes" />
      ) : classes.error ? (
        <Message kind="bad">{classes.error}</Message>
      ) : (classes.data?.length ?? 0) === 0 ? (
        <Card>
          <Empty mark="▥">You are not the class teacher of any class yet.</Empty>
        </Card>
      ) : sheet.busy || !sheet.data ? (
        <Loading what="Loading the register" />
      ) : sheet.error ? (
        <Message kind="bad">{sheet.error}</Message>
      ) : sheet.data.rows.length === 0 ? (
        <Card>
          <Empty mark="☰">No students are in this class yet.</Empty>
        </Card>
      ) : (
        <>
          <Card
            title={`${sheet.data.className} — ${prettyDate(sheet.data.onDate)}`}
            subtitle={
              sheet.data.alreadyMarked
                ? 'Already marked for this day. Changing it and saving will correct it.'
                : 'Not marked yet for this day.'
            }
            action={
              <div className="mark-row">
                <Badge tone="good">{counts.PRESENT ?? 0} present</Badge>
                <Badge tone="bad">{counts.ABSENT ?? 0} absent</Badge>
                {(counts.LATE ?? 0) > 0 && <Badge tone="warn">{counts.LATE} late</Badge>}
                {(counts.LEAVE ?? 0) > 0 && <Badge>{counts.LEAVE} on leave</Badge>}
              </div>
            }
          >
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Roll</th>
                    <th>Student</th>
                    <th>Mark</th>
                  </tr>
                </thead>
                <tbody>
                  {sheet.data.rows.map((row) => (
                    <tr key={row.studentId}>
                      <td className="muted">{row.rollNo ?? '—'}</td>
                      <td>{row.fullName}</td>
                      <td>
                        <div className="mark-choice">
                          {CHOICES.map((choice) => (
                            <button
                              key={choice.value}
                              type="button"
                              className={choice.cls}
                              aria-pressed={marks[row.studentId] === choice.value}
                              onClick={() =>
                                setMarks((old) => ({ ...old, [row.studentId]: choice.value }))
                              }
                            >
                              {choice.label}
                            </button>
                          ))}
                        </div>
                      </td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          </Card>

          <div className="form-foot">
            <button className="btn-primary" onClick={save} disabled={saving}>
              {saving ? 'Saving…' : sheet.data.alreadyMarked ? 'Save correction' : 'Save attendance'}
            </button>
          </div>
        </>
      )}
    </>
  )
}

function ParentAttendance() {
  const [studentId, setStudentId] = useState('')
  const children = useLoad<StudentView[]>(() => api.get<StudentView[]>('/api/students'), [])

  useEffect(() => {
    if (!studentId && children.data && children.data.length > 0) {
      setStudentId(String(children.data[0].id))
    }
  }, [children.data, studentId])

  const history = useLoad<StudentHistory | null>(
    () => (studentId ? api.get<StudentHistory>(`/api/attendance/student/${studentId}`) : Promise.resolve(null)),
    [studentId],
  )

  return (
    <>
      <PageHead title="Attendance" blurb="The last 30 days for each of your children." />

      {(children.data?.length ?? 0) > 1 && (
        <div className="page-actions">
          <Field label="Child">
            <select value={studentId} onChange={(event) => setStudentId(event.target.value)}>
              {children.data?.map((child) => (
                <option key={child.id} value={child.id}>
                  {child.fullName}
                </option>
              ))}
            </select>
          </Field>
        </div>
      )}

      {children.busy ? (
        <Loading what="Loading your children" />
      ) : children.error ? (
        <Message kind="bad">{children.error}</Message>
      ) : (children.data?.length ?? 0) === 0 ? (
        <Card>
          <Empty>No children are linked to your account yet. Ask the school office to link them.</Empty>
        </Card>
      ) : history.busy || !history.data ? (
        <Loading what="Loading attendance" />
      ) : history.error ? (
        <Message kind="bad">{history.error}</Message>
      ) : (
        <Card
          title={history.data.fullName}
          subtitle={`${prettyDate(history.data.from)} to ${prettyDate(history.data.to)}`}
        >
          <div className="tiles">
            <div className="tile">
              <div className="tile-label">Present</div>
              <div className="tile-value">{history.data.daysPresent}</div>
              <div className="tile-hint">of {history.data.daysMarked} days marked</div>
            </div>
            <div className="tile">
              <div className="tile-label">Attendance</div>
              <div className="tile-value">{history.data.percentPresent}%</div>
              <div className="tile-hint">
                <AttendanceBar percent={history.data.percentPresent} />
              </div>
            </div>
          </div>

          {history.data.days.length === 0 ? (
            <Empty>Nothing has been marked in this period yet.</Empty>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    <th>Day</th>
                    <th>Marked</th>
                    <th>Note</th>
                  </tr>
                </thead>
                <tbody>
                  {history.data.days.map((day) => (
                    <tr key={day.onDate}>
                      <td>{prettyDate(day.onDate)}</td>
                      <td>
                        <Badge tone={statusTone(day.status)}>{titleCase(day.status)}</Badge>
                      </td>
                      <td className="muted">{day.remark ?? '—'}</td>
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </Card>
      )}
    </>
  )
}
