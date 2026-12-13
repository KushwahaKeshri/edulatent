import { useState } from 'react'
import { ApiError, api } from '../api'
import type { FeeHeadView, InvoiceView, Receipt, StudentView } from '../api'
import { useAuth } from '../auth'
import { useLoad } from '../components/useLoad'
import {
  Badge,
  Card,
  Empty,
  Field,
  Loading,
  Message,
  Modal,
  PageHead,
  money,
  prettyDate,
  statusTone,
  titleCase,
} from '../components/ui'

const MODES = ['CASH', 'UPI', 'BANK_TRANSFER', 'CHEQUE', 'CARD', 'ONLINE']

export default function Fees() {
  const { is } = useAuth()
  const isAdmin = is('SCHOOL_ADMIN')

  const [raising, setRaising] = useState(false)
  const [payingFor, setPayingFor] = useState<InvoiceView | null>(null)
  const [receipt, setReceipt] = useState<Receipt | null>(null)
  const [showHeads, setShowHeads] = useState(false)
  const [banner, setBanner] = useState<{ kind: 'good' | 'bad'; text: string } | null>(null)

  const invoices = useLoad<InvoiceView[]>(() => api.get<InvoiceView[]>('/api/invoices'), [])

  async function openReceipt(paymentId: number) {
    setBanner(null)
    try {
      setReceipt(await api.get<Receipt>(`/api/payments/${paymentId}/receipt`))
    } catch (cause) {
      setBanner({ kind: 'bad', text: cause instanceof ApiError ? cause.message : 'Could not open the receipt' })
    }
  }

  async function cancel(invoice: InvoiceView) {
    setBanner(null)
    try {
      await api.post(`/api/invoices/${invoice.id}/cancel`)
      invoices.reload()
      setBanner({ kind: 'good', text: `${invoice.number} cancelled.` })
    } catch (cause) {
      setBanner({ kind: 'bad', text: cause instanceof ApiError ? cause.message : 'Could not cancel the bill' })
    }
  }

  const rows = invoices.data ?? []
  const totalDue = rows
    .filter((invoice) => invoice.status !== 'CANCELLED')
    .reduce((sum, invoice) => sum + Number(invoice.balance), 0)

  return (
    <>
      <PageHead
        title="Fees"
        blurb={isAdmin ? 'Raise bills, take payments and print receipts.' : 'Your bills and receipts.'}
      />

      {banner && <Message kind={banner.kind}>{banner.text}</Message>}

      {isAdmin && (
        <div className="page-actions">
          <button className="btn-primary" onClick={() => setRaising(true)}>
            Raise a bill
          </button>
          <button onClick={() => setShowHeads(true)}>Fee heads</button>
        </div>
      )}

      {totalDue > 0 && (
        <div className="tiles">
          <div className="tile">
            <div className="tile-label">Still to pay</div>
            <div className="tile-value">{money(totalDue)}</div>
            <div className="tile-hint">across {rows.filter((i) => Number(i.balance) > 0).length} bills</div>
          </div>
        </div>
      )}

      {invoices.busy ? (
        <Loading what="Loading fees" />
      ) : invoices.error ? (
        <Message kind="bad">{invoices.error}</Message>
      ) : rows.length === 0 ? (
        <Card>
          <Empty mark="₹">{isAdmin ? 'No bills raised yet.' : 'You have no bills.'}</Empty>
        </Card>
      ) : (
        <div className="stack">
          {rows.map((invoice) => (
            <Card
              key={invoice.id}
              title={`${invoice.number} — ${invoice.title}`}
              subtitle={`${invoice.studentName ?? ''}${invoice.className ? ` · ${invoice.className}` : ''} · issued ${prettyDate(invoice.issueDate)}${invoice.dueDate ? `, due ${prettyDate(invoice.dueDate)}` : ''}`}
              action={<Badge tone={statusTone(invoice.status)}>{titleCase(invoice.status)}</Badge>}
            >
              <div className="table-wrap" style={{ marginBottom: 12 }}>
                <table>
                  <thead>
                    <tr>
                      <th>What for</th>
                      <th className="num">Amount</th>
                    </tr>
                  </thead>
                  <tbody>
                    {invoice.items.map((item) => (
                      <tr key={item.id}>
                        <td>{item.description}</td>
                        <td className="num">{money(item.amount)}</td>
                      </tr>
                    ))}
                    <tr>
                      <td>
                        <b>Total</b>
                      </td>
                      <td className="num">
                        <b>{money(invoice.total)}</b>
                      </td>
                    </tr>
                    <tr>
                      <td>Paid</td>
                      <td className="num">{money(invoice.paidAmount)}</td>
                    </tr>
                    <tr>
                      <td>
                        <b>Still to pay</b>
                      </td>
                      <td className="num">
                        <b>{money(invoice.balance)}</b>
                      </td>
                    </tr>
                  </tbody>
                </table>
              </div>

              {invoice.payments.length > 0 && (
                <div className="row-between" style={{ marginBottom: 10 }}>
                  <div className="small muted">Payments received</div>
                  <div className="mark-row">
                    {invoice.payments.map((payment) => (
                      <button key={payment.id} className="btn-sm" onClick={() => openReceipt(payment.id)}>
                        {payment.receiptNo} · {money(payment.amount)} · {titleCase(payment.mode)}
                      </button>
                    ))}
                  </div>
                </div>
              )}

              {isAdmin && invoice.status !== 'CANCELLED' && (
                <div className="form-foot">
                  {Number(invoice.paidAmount) === 0 && (
                    <button className="btn-danger btn-sm" onClick={() => cancel(invoice)}>
                      Cancel this bill
                    </button>
                  )}
                  {Number(invoice.balance) > 0 && (
                    <button className="btn-primary btn-sm" onClick={() => setPayingFor(invoice)}>
                      Record a payment
                    </button>
                  )}
                </div>
              )}
            </Card>
          ))}
        </div>
      )}

      {raising && (
        <RaiseBill
          onClose={() => setRaising(false)}
          onSaved={() => {
            setRaising(false)
            invoices.reload()
            setBanner({ kind: 'good', text: 'Bill raised.' })
          }}
        />
      )}

      {payingFor && (
        <TakePayment
          invoice={payingFor}
          onClose={() => setPayingFor(null)}
          onPaid={(result) => {
            setPayingFor(null)
            invoices.reload()
            setReceipt(result)
          }}
        />
      )}

      {receipt && <ReceiptView receipt={receipt} onClose={() => setReceipt(null)} />}
      {showHeads && <FeeHeads onClose={() => setShowHeads(false)} />}
    </>
  )
}

function RaiseBill({ onClose, onSaved }: { onClose: () => void; onSaved: () => void }) {
  const students = useLoad<StudentView[]>(() => api.get<StudentView[]>('/api/students'), [])
  const heads = useLoad<FeeHeadView[]>(() => api.get<FeeHeadView[]>('/api/fee-heads'), [])

  const [studentId, setStudentId] = useState('')
  const [title, setTitle] = useState('')
  const [dueDate, setDueDate] = useState('')
  const [picked, setPicked] = useState<number[]>([])
  const [extraWhat, setExtraWhat] = useState('')
  const [extraAmount, setExtraAmount] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const pickedTotal = (heads.data ?? [])
    .filter((head) => picked.includes(head.id))
    .reduce((sum, head) => sum + Number(head.amount), 0)
  const total = pickedTotal + (extraAmount ? Number(extraAmount) : 0)

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      await api.post('/api/invoices', {
        studentId: Number(studentId),
        title: title || null,
        dueDate: dueDate || null,
        feeHeadIds: picked,
        items:
          extraWhat && extraAmount ? [{ description: extraWhat, amount: Number(extraAmount) }] : [],
      })
      onSaved()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not raise the bill')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal title="Raise a bill" subtitle="Pick the usual fees, or type a one-off line." onClose={onClose}>
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>

        <Field label="Student">
          <select value={studentId} onChange={(event) => setStudentId(event.target.value)} required>
            <option value="">Choose a student</option>
            {(students.data ?? []).map((student) => (
              <option key={student.id} value={student.id}>
                {student.fullName}
                {student.className ? ` — ${student.className}` : ''}
              </option>
            ))}
          </select>
        </Field>

        <div className="form-grid">
          <Field label="What is this bill for" note="Left blank, it says School fees">
            <input value={title} onChange={(event) => setTitle(event.target.value)} />
          </Field>
          <Field label="Due by" note="Left blank, 15 days from today">
            <input type="date" value={dueDate} onChange={(event) => setDueDate(event.target.value)} />
          </Field>
        </div>

        {(heads.data?.length ?? 0) > 0 && (
          <Field label="Fees to include">
            <div className="stack" style={{ gap: 6 }}>
              {heads.data?.map((head) => (
                <label key={head.id} style={{ display: 'flex', gap: 8, alignItems: 'center', fontWeight: 400 }}>
                  <input
                    type="checkbox"
                    style={{ width: 'auto' }}
                    checked={picked.includes(head.id)}
                    onChange={(event) =>
                      setPicked((old) =>
                        event.target.checked ? [...old, head.id] : old.filter((id) => id !== head.id),
                      )
                    }
                  />
                  <span style={{ flex: 1 }}>{head.name}</span>
                  <span className="muted">{money(head.amount)}</span>
                </label>
              ))}
            </div>
          </Field>
        )}

        <div className="form-grid">
          <Field label="Anything else" note="Optional one-off line">
            <input
              value={extraWhat}
              onChange={(event) => setExtraWhat(event.target.value)}
              placeholder="Trip to the science museum"
            />
          </Field>
          <Field label="Amount">
            <input
              type="number"
              min="0"
              step="0.01"
              value={extraAmount}
              onChange={(event) => setExtraAmount(event.target.value)}
            />
          </Field>
        </div>

        <div className="row-between">
          <b>Bill total</b>
          <b>{money(total)}</b>
        </div>

        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy || total <= 0}>
            {busy ? 'Saving…' : 'Raise bill'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

function TakePayment({
  invoice,
  onClose,
  onPaid,
}: {
  invoice: InvoiceView
  onClose: () => void
  onPaid: (receipt: Receipt) => void
}) {
  const [amount, setAmount] = useState(String(invoice.balance))
  const [mode, setMode] = useState('CASH')
  const [reference, setReference] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function save(event: React.FormEvent) {
    event.preventDefault()
    setBusy(true)
    setError('')
    try {
      const receipt = await api.post<Receipt>(`/api/invoices/${invoice.id}/payments`, {
        amount: Number(amount),
        mode,
        reference: reference || null,
      })
      onPaid(receipt)
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not record the payment')
    } finally {
      setBusy(false)
    }
  }

  return (
    <Modal
      title="Record a payment"
      subtitle={`${invoice.number} · ${invoice.studentName} · ${money(invoice.balance)} still to pay`}
      onClose={onClose}
    >
      <form onSubmit={save}>
        <Message kind="bad">{error}</Message>
        <div className="form-grid">
          <Field label="Amount received">
            <input
              type="number"
              min="0.01"
              step="0.01"
              max={invoice.balance}
              value={amount}
              onChange={(event) => setAmount(event.target.value)}
              required
              autoFocus
            />
          </Field>
          <Field label="How it was paid">
            <select value={mode} onChange={(event) => setMode(event.target.value)}>
              {MODES.map((option) => (
                <option key={option} value={option}>
                  {titleCase(option)}
                </option>
              ))}
            </select>
          </Field>
        </div>
        <Field label="Reference" note="Cheque number, UPI reference — anything to find it again">
          <input value={reference} onChange={(event) => setReference(event.target.value)} />
        </Field>
        <div className="form-foot">
          <button type="button" className="btn-quiet" onClick={onClose}>
            Cancel
          </button>
          <button className="btn-primary" type="submit" disabled={busy}>
            {busy ? 'Saving…' : 'Record payment'}
          </button>
        </div>
      </form>
    </Modal>
  )
}

function ReceiptView({ receipt, onClose }: { receipt: Receipt; onClose: () => void }) {
  return (
    <Modal title="Receipt" subtitle={receipt.receiptNo} onClose={onClose}>
      <div className="receipt">
        <div style={{ textAlign: 'center', marginBottom: 10 }}>
          <b>{receipt.schoolName}</b>
        </div>
        <div className="receipt-rule" />
        <div className="receipt-line">
          <span>Receipt no</span>
          <span>{receipt.receiptNo}</span>
        </div>
        <div className="receipt-line">
          <span>Date</span>
          <span>{prettyDate(receipt.paidOn)}</span>
        </div>
        <div className="receipt-line">
          <span>Student</span>
          <span>{receipt.studentName}</span>
        </div>
        {receipt.className && (
          <div className="receipt-line">
            <span>Class</span>
            <span>{receipt.className}</span>
          </div>
        )}
        <div className="receipt-line">
          <span>Against bill</span>
          <span>{receipt.invoiceNumber}</span>
        </div>
        <div className="receipt-line">
          <span>Paid by</span>
          <span>
            {titleCase(receipt.mode)}
            {receipt.reference ? ` (${receipt.reference})` : ''}
          </span>
        </div>
        <div className="receipt-rule" />
        <div className="receipt-line receipt-total">
          <span>Amount received</span>
          <span>{money(receipt.amount)}</span>
        </div>
        <div className="receipt-rule" />
        <div className="receipt-line">
          <span>Bill total</span>
          <span>{money(receipt.invoiceTotal)}</span>
        </div>
        <div className="receipt-line">
          <span>Paid so far</span>
          <span>{money(receipt.invoicePaid)}</span>
        </div>
        <div className="receipt-line">
          <span>Still to pay</span>
          <span>{money(receipt.invoiceBalance)}</span>
        </div>
      </div>
      <div className="form-foot">
        <button onClick={() => window.print()}>Print</button>
        <button className="btn-primary" onClick={onClose}>
          Done
        </button>
      </div>
    </Modal>
  )
}

function FeeHeads({ onClose }: { onClose: () => void }) {
  const heads = useLoad<FeeHeadView[]>(() => api.get<FeeHeadView[]>('/api/fee-heads'), [])
  const [name, setName] = useState('')
  const [amount, setAmount] = useState('')
  const [error, setError] = useState('')

  async function add(event: React.FormEvent) {
    event.preventDefault()
    setError('')
    try {
      await api.post('/api/fee-heads', { name, amount: Number(amount) })
      setName('')
      setAmount('')
      heads.reload()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not add the fee')
    }
  }

  async function retire(id: number) {
    try {
      await api.del(`/api/fee-heads/${id}`)
      heads.reload()
    } catch (cause) {
      setError(cause instanceof ApiError ? cause.message : 'Could not retire the fee')
    }
  }

  return (
    <Modal
      title="Fee heads"
      subtitle="The fees you charge again and again, so a bill is a few taps."
      onClose={onClose}
    >
      <Message kind="bad">{error}</Message>

      <form className="inline-form" onSubmit={add} style={{ marginBottom: 16 }}>
        <Field label="Fee name">
          <input value={name} onChange={(event) => setName(event.target.value)} required placeholder="Tuition" />
        </Field>
        <Field label="Amount">
          <input
            type="number"
            min="0.01"
            step="0.01"
            value={amount}
            onChange={(event) => setAmount(event.target.value)}
            required
          />
        </Field>
        <button className="btn-primary" type="submit">
          Add
        </button>
      </form>

      {heads.busy ? (
        <Loading />
      ) : (heads.data?.length ?? 0) === 0 ? (
        <Empty>No fee heads yet.</Empty>
      ) : (
        <div className="table-wrap">
          <table>
            <tbody>
              {heads.data?.map((head) => (
                <tr key={head.id}>
                  <td>{head.name}</td>
                  <td className="num">{money(head.amount)}</td>
                  <td style={{ width: 1 }}>
                    <button className="btn-quiet btn-sm" onClick={() => retire(head.id)}>
                      Retire
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </Modal>
  )
}
