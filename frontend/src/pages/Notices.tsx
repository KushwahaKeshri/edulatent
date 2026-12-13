import { useState } from 'react'
import { ApiError, api } from '../api'
import type { NoticeView, SchoolClassView } from '../api'
import { useAuth } from '../auth'
import { useLoad } from '../components/useLoad'
import { Badge, Card, Empty, Field, Loading, Message, Modal, PageHead, prettyWhen } from '../components/ui'

export default function Notices() {
  const { is, user } = useAuth()
  const canPost = is('SCHOOL_ADMIN', 'TEACHER')
  const [posting, setPosting] = useState(false)
  const [banner, setBanner] = useState('')

  const notices = useLoad<NoticeView[]>(() => api.get<NoticeView[]>('/api/notices'), [])

  async function takeDown(id: number) {
    setBanner('')
    try {
      await api.del(`/api/notices/${id}`)
      notices.reload()
    } catch (cause) {
      setBanner(cause instanceof ApiError ? cause.message : 'Could not take the notice down')
    }
  }

  const rows = notices.data ?? []

  return (
    <>
      <PageHead
        title="Notices"
        blurb={canPost ? 'What the school wants everyone to know.' : 'Notices from the school.'}
      />

      <Message kind="bad">{banner}</Message>

      {canPost && (
        <div className="page-actions">
          <button className="btn-primary" onClick={() => setPosting(true)}>
            Post a notice
          </button>
        </div>
      )}

      {notices.busy ? (
        <Loading what="Loading notices" />
      ) : notices.error ? (
        <Message kind="bad">{notices.error}</Message>
      ) : rows.length === 0 ? (
        <Card>
          <Empty mark="◈">Nothing posted yet.</Empty>
        </Card>
      ) : (
        <div className="stack">
          {rows.map((notice) => (
            <Card key={notice.id}>
              <div className="card-head" style={{ marginBottom: 6 }}>
                <div>
                  <h3>{notice.title}</h3>
                  <p>
                    {notice.postedBy ?? 'The school'} · {prettyWhen(notice.createdAt)}
                  </p>
                </div>
                <div className="mark-row">
                  {notice.audience === 'WHOLE_SCHOOL' ? (
                    <Badge tone="brand">Whole school</Badge>
                  ) : (
                    <Badge tone="accent">{notice.className ?? 'One class'}</Badge>
                  )}
                  {(is('SCHOOL_ADMIN') || user?.fullName === notice.postedBy) && (
                    <button className="btn-quiet btn-sm" onClick={() => takeDown(notice.id)}>
                      Take down
                    </button>
                  )}
                </div>
              </div>
              <p className="notice-body">{notice.body}</p>
            </Card>
          ))}
        </div>
      )}

      {posting && (
        <PostNotice
          onClose={() => setPosting(false)}
          onPosted={() => {
            setPosting(false)
            notices.reload()
          }}
        />
      )}
    </>
  )
}

function PostNotice({ onClose, onPosted }: { onClose: () => void; onPosted: () => void }) {
  const { is } = useAuth()
  const classes = useLoad<SchoolClassView[]>(() => api.get<SchoolClassView[]>('/api/classes'), [])

  // A teacher may only post to a class they teach, so the whole-school option is not offered.
  const [classId, setClassId] = useState(is('TEACHER') ? '' : 'ALL')
  const [title, setTitle] = useState('')
  const [body, setBody] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.post('/api/notices', {
        title,
        body,
        classId: classId === 'ALL' || classId === '' ? null : Number(classId),
      })
      onPosted()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not post the notice')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title="Post a notice" subtitle="Everyone it is addressed to will see it when they sign in." onClose={onClose}>
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>

        <Field label="Who should see this">
          <select value={classId} onChange={(event) => setClassId(event.target.value)} required>
            {is('SCHOOL_ADMIN') && <option value="ALL">The whole school</option>}
            {is('TEACHER') && <option value="">Choose a class</option>}
            {(classes.data ?? []).map((sc) => (
              <option key={sc.id} value={sc.id}>
                {sc.label} only
              </option>
            ))}
          </select>
        </Field>

        <Field label="Title">
          <input value={title} onChange={(event) => setTitle(event.target.value)} required autoFocus />
        </Field>

        <Field label="Notice">
          <textarea value={body} onChange={(event) => setBody(event.target.value)} required />
        </Field>

        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy || classId === ''}>
            {busy ? 'Posting…' : 'Post notice'}
          </button>
        </div>
      </form>
    </Modal>
  )
}
