import { Link } from 'react-router-dom'
import { api } from '../api'
import type { Dashboard } from '../api'
import { useAuth } from '../auth'
import { useLoad } from '../components/useLoad'
import { AttendanceBar, Badge, Card, Empty, Loading, Message, PageHead, money } from '../components/ui'

export default function DashboardPage() {
  const { user } = useAuth()
  const { data, error, busy } = useLoad<Dashboard>(() => api.get<Dashboard>('/api/dashboard'), [])

  if (busy) return <Loading what="Loading your home screen" />
  if (error) return <Message kind="bad">{error}</Message>
  if (!data) return null

  const greeting = user?.fullName?.split(' ')[0] ?? 'there'

  return (
    <>
      <PageHead
        title={`Good day, ${greeting}`}
        blurb={data.role === 'SUPER_ADMIN' ? 'Every school on the platform.' : data.schoolName}
      />

      <div className="tiles">
        {data.tiles.map((tile) => (
          <div className="tile" key={tile.label}>
            <div className="tile-label">{tile.label}</div>
            <div className="tile-value">{tile.value}</div>
            <div className="tile-hint">{tile.hint}</div>
          </div>
        ))}
      </div>

      {data.role === 'SUPER_ADMIN' && (
        <Card title="Schools" subtitle="Everyone paying for EduTenant" action={<Link className="btn btn-sm" to="/schools">Manage</Link>}>
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>School</th>
                  <th>Code</th>
                  <th className="num">Students</th>
                  <th>State</th>
                </tr>
              </thead>
              <tbody>
                {data.schools.map((school) => (
                  <tr key={school.schoolId}>
                    <td>{school.name}</td>
                    <td className="muted">{school.code}</td>
                    <td className="num">{school.studentCount}</td>
                    <td>
                      <Badge tone={school.active ? 'good' : 'bad'}>{school.active ? 'Active' : 'Switched off'}</Badge>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {data.myClasses.length > 0 && (
        <Card
          title={data.role === 'TEACHER' ? 'My classes' : 'Classes'}
          subtitle="Attendance marked today is shown against each class"
          action={<Link className="btn btn-sm" to="/attendance">Go to attendance</Link>}
        >
          <div className="table-wrap">
            <table>
              <thead>
                <tr>
                  <th>Class</th>
                  <th className="num">Students</th>
                  <th>Today</th>
                </tr>
              </thead>
              <tbody>
                {data.myClasses.map((line) => (
                  <tr key={line.classId}>
                    <td>{line.className}</td>
                    <td className="num">{line.studentCount}</td>
                    <td>
                      {line.attendanceMarkedToday ? (
                        <Badge tone="good">Marked</Badge>
                      ) : (
                        <Badge tone="warn">Not marked yet</Badge>
                      )}
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        </Card>
      )}

      {data.role === 'PARENT' && (
        <Card title="My children" subtitle="Attendance over the last 30 days, and anything still to pay">
          {data.myChildren.length === 0 ? (
            <Empty>No children are linked to your account yet. Ask the school office to link them.</Empty>
          ) : (
            // A list rather than a table: a parent is usually on a phone, where a
            // four-column table would run off the side of the screen.
            <div className="child-list">
              {data.myChildren.map((child) => (
                <div className="child-row" key={child.studentId}>
                  <div className="child-name">
                    {child.fullName}
                    <span className="row-sub">{child.className ?? 'No class yet'}</span>
                  </div>
                  <div className="child-fact">
                    <span className="child-fact-label">Attendance, last 30 days</span>
                    <AttendanceBar percent={child.attendancePercent30Days} />
                  </div>
                  <div className="child-fact">
                    <span className="child-fact-label">Fees</span>
                    {Number(child.feesOutstanding) > 0 ? (
                      <Badge tone="warn">{money(child.feesOutstanding)} due</Badge>
                    ) : (
                      <Badge tone="good">Nothing due</Badge>
                    )}
                  </div>
                </div>
              ))}
            </div>
          )}
        </Card>
      )}

      {data.role === 'SCHOOL_ADMIN' && (
        <Card title="Quick actions">
          <div className="page-actions" style={{ marginBottom: 0 }}>
            <Link className="btn" to="/students">Add a student</Link>
            <Link className="btn" to="/fees">Raise a bill</Link>
            <Link className="btn" to="/notices">Post a notice</Link>
            <Link className="btn" to="/people">Add a teacher or parent</Link>
          </div>
        </Card>
      )}
    </>
  )
}
