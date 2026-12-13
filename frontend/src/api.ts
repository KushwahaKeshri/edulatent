// One place for every call to the backend. The address can be changed without touching
// any screen: set VITE_API_BASE_URL when building. Empty means "the same server that
// served this page", which is what happens when the jar serves both.
const BASE = (import.meta.env.VITE_API_BASE_URL ?? '').replace(/\/$/, '')

const TOKEN_KEY = 'edutenant.token'
const USER_KEY = 'edutenant.user'

export type Role = 'SUPER_ADMIN' | 'SCHOOL_ADMIN' | 'TEACHER' | 'PARENT'

export interface SignedInUser {
  userId: number
  email: string
  fullName: string
  role: Role
  schoolId: number | null
  schoolName: string | null
}

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

export function savedToken(): string | null {
  try {
    return localStorage.getItem(TOKEN_KEY)
  } catch {
    return null
  }
}

export function savedUser(): SignedInUser | null {
  try {
    const raw = localStorage.getItem(USER_KEY)
    return raw ? (JSON.parse(raw) as SignedInUser) : null
  } catch {
    return null
  }
}

export function remember(token: string, user: SignedInUser) {
  try {
    localStorage.setItem(TOKEN_KEY, token)
    localStorage.setItem(USER_KEY, JSON.stringify(user))
  } catch {
    // A browser with storage switched off still works for this session.
  }
}

export function forget() {
  try {
    localStorage.removeItem(TOKEN_KEY)
    localStorage.removeItem(USER_KEY)
  } catch {
    /* nothing to clear */
  }
}

async function request<T>(path: string, options: RequestInit = {}): Promise<T> {
  const headers = new Headers(options.headers)
  const token = savedToken()
  if (token) headers.set('Authorization', `Bearer ${token}`)
  if (options.body && !(options.body instanceof FormData)) {
    headers.set('Content-Type', 'application/json')
  }

  let response: Response
  try {
    response = await fetch(`${BASE}${path}`, { ...options, headers })
  } catch {
    throw new ApiError(0, 'Could not reach the server. Check that it is running.')
  }

  if (response.status === 401) {
    forget()
    throw new ApiError(401, 'Your session has ended. Please sign in again.')
  }
  if (!response.ok) {
    let message = `Something went wrong (${response.status})`
    try {
      const body = await response.json()
      message = body.error ?? body.message ?? message
    } catch {
      /* keep the fallback message */
    }
    throw new ApiError(response.status, message)
  }
  if (response.status === 204) return undefined as T
  const text = await response.text()
  return (text ? JSON.parse(text) : undefined) as T
}

export const api = {
  get: <T>(path: string) => request<T>(path),
  post: <T>(path: string, body?: unknown) =>
    request<T>(path, { method: 'POST', body: body === undefined ? undefined : JSON.stringify(body) }),
  put: <T>(path: string, body?: unknown) =>
    request<T>(path, { method: 'PUT', body: body === undefined ? undefined : JSON.stringify(body) }),
  del: <T>(path: string) => request<T>(path, { method: 'DELETE' }),
  upload: <T>(path: string, file: File) => {
    const form = new FormData()
    form.append('file', file)
    return request<T>(path, { method: 'POST', body: form })
  },
}

// ---------- shapes the API returns ----------

export interface LoginResponse {
  token: string
  expiresInMinutes: number
  user: SignedInUser
}

export interface Tile {
  label: string
  value: string
  hint: string
}

export interface ClassLine {
  classId: number
  className: string
  studentCount: number
  attendanceMarkedToday: boolean
}

export interface ChildLine {
  studentId: number
  fullName: string
  className: string | null
  attendancePercent30Days: number
  feesOutstanding: number
}

export interface SchoolLine {
  schoolId: number
  name: string
  code: string
  studentCount: number
  active: boolean
}

export interface Dashboard {
  role: Role
  schoolName: string
  tiles: Tile[]
  myClasses: ClassLine[]
  myChildren: ChildLine[]
  schools: SchoolLine[]
  extra: Record<string, unknown>
}

export interface SchoolClassView {
  id: number
  name: string
  section: string
  label: string
  academicYearId: number | null
  teacherUserId: number | null
  teacherName: string | null
  studentCount: number
}

export interface StudentView {
  id: number
  admissionNo: string | null
  fullName: string
  rollNo: string | null
  gender: string | null
  dateOfBirth: string | null
  guardianName: string | null
  guardianPhone: string | null
  classId: number | null
  className: string | null
  active: boolean
  parentEmails: string[]
}

export interface UserView {
  id: number
  email: string
  fullName: string
  phone: string | null
  role: Role
  active: boolean
  linkedStudentIds: number[]
}

export interface SheetRow {
  studentId: number
  fullName: string
  rollNo: string | null
  status: string | null
  remark: string | null
}

export interface Sheet {
  classId: number
  className: string
  onDate: string
  alreadyMarked: boolean
  rows: SheetRow[]
}

export interface HistoryDay {
  onDate: string
  status: string
  remark: string | null
}

export interface StudentHistory {
  studentId: number
  fullName: string
  from: string
  to: string
  daysMarked: number
  daysPresent: number
  percentPresent: number
  days: HistoryDay[]
}

export interface FeeHeadView {
  id: number
  name: string
  amount: number
  active: boolean
}

export interface InvoiceItemView {
  id: number
  description: string
  amount: number
}

export interface PaymentView {
  id: number
  receiptNo: string
  amount: number
  mode: string
  reference: string | null
  paidOn: string
}

export interface InvoiceView {
  id: number
  number: string
  title: string
  studentId: number
  studentName: string | null
  className: string | null
  issueDate: string
  dueDate: string | null
  total: number
  paidAmount: number
  balance: number
  status: string
  items: InvoiceItemView[]
  payments: PaymentView[]
}

export interface Receipt {
  receiptNo: string
  schoolName: string
  studentName: string
  className: string | null
  invoiceNumber: string
  amount: number
  mode: string
  reference: string | null
  paidOn: string
  invoiceTotal: number
  invoicePaid: number
  invoiceBalance: number
}

export interface NoticeView {
  id: number
  title: string
  body: string
  audience: 'WHOLE_SCHOOL' | 'CLASS'
  classId: number | null
  className: string | null
  postedBy: string | null
  createdAt: string
}

export interface AcademicYearView {
  id: number
  name: string
  startDate: string
  endDate: string
  current: boolean
}

export interface ImportRow {
  line: number
  fullName: string
  imported: boolean
  message: string
}

export interface ImportResult {
  totalRows: number
  imported: number
  skipped: number
  rows: ImportRow[]
}
