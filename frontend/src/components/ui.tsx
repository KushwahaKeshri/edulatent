import type { ReactNode } from 'react'

export function Logo({ size = 30 }: { size?: number }) {
  return (
    <div className="logo-mark" style={{ width: size, height: size, fontSize: size * 0.5 }}>
      E
    </div>
  )
}

export function Card({
  title,
  subtitle,
  action,
  children,
}: {
  title?: string
  subtitle?: string
  action?: ReactNode
  children: ReactNode
}) {
  return (
    <section className="card">
      {(title || action) && (
        <div className="card-head">
          <div>
            {title && <h3>{title}</h3>}
            {subtitle && <p>{subtitle}</p>}
          </div>
          {action}
        </div>
      )}
      {children}
    </section>
  )
}

export function Field({
  label,
  note,
  children,
}: {
  label: string
  note?: string
  children: ReactNode
}) {
  return (
    <div className="field">
      <label>{label}</label>
      {children}
      {note && <span className="field-note">{note}</span>}
    </div>
  )
}

export function Message({ kind, children }: { kind: 'bad' | 'good' | 'info'; children: ReactNode }) {
  if (!children) return null
  return <div className={`message message-${kind}`}>{children}</div>
}

export function Badge({ tone = 'plain', children }: { tone?: string; children: ReactNode }) {
  const cls = tone === 'plain' ? 'badge' : `badge badge-${tone}`
  return <span className={cls}>{children}</span>
}

export function Empty({ mark = '—', children }: { mark?: string; children: ReactNode }) {
  return (
    <div className="empty">
      <div className="empty-mark">{mark}</div>
      <div>{children}</div>
    </div>
  )
}

export function Loading({ what = 'Loading' }: { what?: string }) {
  return <div className="spinner">{what}…</div>
}

export function Modal({
  title,
  subtitle,
  onClose,
  children,
}: {
  title: string
  subtitle?: string
  onClose: () => void
  children: ReactNode
}) {
  return (
    <div className="overlay" onClick={onClose}>
      <div className="modal" onClick={(event) => event.stopPropagation()}>
        <div className="modal-head">
          <div>
            <h2>{title}</h2>
            {subtitle && <p>{subtitle}</p>}
          </div>
          <button className="btn-quiet btn-sm" onClick={onClose} aria-label="Close">
            ✕
          </button>
        </div>
        {children}
      </div>
    </div>
  )
}

export function PageHead({ title, blurb }: { title: string; blurb?: string }) {
  return (
    <div className="page-head">
      <h1>{title}</h1>
      {blurb && <p>{blurb}</p>}
    </div>
  )
}

/** Shows money the way Indian schools write it. */
export function money(amount: number | string | null | undefined): string {
  const value = Number(amount ?? 0)
  return `₹${value.toLocaleString('en-IN', { minimumFractionDigits: 2, maximumFractionDigits: 2 })}`
}

/** Shows a yyyy-mm-dd date the way people read it. */
export function prettyDate(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value.length <= 10 ? `${value}T00:00:00` : value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleDateString('en-IN', { day: 'numeric', month: 'short', year: 'numeric' })
}

export function prettyWhen(value: string | null | undefined): string {
  if (!value) return '—'
  const date = new Date(value)
  if (Number.isNaN(date.getTime())) return value
  return date.toLocaleString('en-IN', {
    day: 'numeric',
    month: 'short',
    hour: 'numeric',
    minute: '2-digit',
  })
}

/** Today in the browser's own timezone — never UTC, which would be yesterday in India before 05:30. */
export function todayLocal(): string {
  const now = new Date()
  const month = `${now.getMonth() + 1}`.padStart(2, '0')
  const day = `${now.getDate()}`.padStart(2, '0')
  return `${now.getFullYear()}-${month}-${day}`
}

export function AttendanceBar({ percent }: { percent: number }) {
  const tone = percent >= 85 ? '' : percent >= 70 ? ' is-mid' : ' is-low'
  return (
    <div className="mark-row">
      <div className={`bar${tone}`}>
        <span style={{ width: `${Math.max(0, Math.min(100, percent))}%` }} />
      </div>
      <span className="small muted">{percent}%</span>
    </div>
  )
}

export function statusTone(status: string): string {
  switch (status) {
    case 'PRESENT':
    case 'PAID':
      return 'good'
    case 'ABSENT':
    case 'UNPAID':
      return 'bad'
    case 'LATE':
    case 'PARTIAL':
      return 'warn'
    default:
      return 'plain'
  }
}

export function titleCase(value: string): string {
  return value
    .toLowerCase()
    .split('_')
    .map((word) => word.charAt(0).toUpperCase() + word.slice(1))
    .join(' ')
}
