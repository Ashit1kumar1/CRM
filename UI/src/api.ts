export interface RegistrationRequest {
  name: string
  email: string
  courseLevel: string
  course: string
  mobileNumber: string
  stateId: number
  cityId: number
}

/** A state or city from GET /api/states and GET /api/states/{id}/cities. */
export interface Option {
  id: number
  name: string
}

export interface RegistrationResponse {
  registrationId: string
  message: string
  otpExpiresAt: string
}

export interface CustomerResponse {
  accountNumber: string
  name: string
  email: string
  course: string
  /** UG, PG, Diploma, ...; null for accounts created before course levels. */
  courseLevel: string | null
  mobileNumber: string
  state: string | null
  city: string | null
  createdAt: string
}

export interface MessageResponse {
  message: string
}

export interface TokenResponse {
  accessToken: string
  tokenType: string
  expiresInSeconds: number
  accountNumber: string
}

/** GET /api/accounts/me/exam-results: proctored exam results imported from CodeTantra. */
export interface ExamResult {
  examId: string | null
  examName: string | null
  score: number | null
  maxScore: number | null
  result: string | null
  proctoringStatus: string | null
  violations: number | null
  attemptedAt: string | null
}

/** GET /api/college. Optional text is null when not configured. */
export interface College {
  name: string
  subtitle: string | null
  logoUrl: string | null
  tagline: string | null
  headline: string | null
  description: string | null
  admissionsText: string | null
  accreditations: string[]
  highlights: string[]
  programs: string[]
  contact: { phone: string | null; email: string | null; website: string | null; address: string | null }
  theme: { primary: string; accent: string }
}

interface ProblemDetail {
  title?: string
  status?: number
  detail?: string
  errors?: { field: string; message: string }[]
}

export class ApiError extends Error {
  readonly status: number
  readonly fieldErrors: Record<string, string>

  constructor(status: number, message: string, fieldErrors: Record<string, string> = {}) {
    super(message)
    this.name = 'ApiError'
    this.status = status
    this.fieldErrors = fieldErrors
  }
}

const UNREACHABLE = 'Cannot reach the server. Make sure the backend is running on http://localhost:8080.'

async function request<T>(path: string, init: { method?: string; body?: unknown; token?: string } = {}): Promise<T> {
  const headers: Record<string, string> = { Accept: 'application/json' }
  if (init.body !== undefined) headers['Content-Type'] = 'application/json'
  if (init.token) headers.Authorization = `Bearer ${init.token}`

  let response: Response
  try {
    response = await fetch(path, {
      method: init.method ?? 'GET',
      headers,
      body: init.body === undefined ? undefined : JSON.stringify(init.body),
    })
  } catch {
    throw new ApiError(0, UNREACHABLE)
  }

  const text = await response.text()
  let data: unknown = undefined
  if (text) {
    try {
      data = JSON.parse(text)
    } catch {
      data = undefined
    }
  }

  if (response.ok) return data as T

  const problem = (data ?? {}) as ProblemDetail
  if (!problem.title && !problem.detail && response.status >= 500) {
    // The Vite proxy answers with an empty 5xx when the backend is down.
    throw new ApiError(response.status, UNREACHABLE)
  }
  const fieldErrors: Record<string, string> = {}
  for (const error of problem.errors ?? []) {
    fieldErrors[error.field] ??= error.message
  }
  const message = problem.detail || problem.title || `Request failed (HTTP ${response.status}).`
  throw new ApiError(response.status, message, fieldErrors)
}

export const api = {
  register: (body: RegistrationRequest) =>
    request<RegistrationResponse>('/api/registrations', { method: 'POST', body }),

  resendRegistrationOtp: (registrationId: string) =>
    request<RegistrationResponse>(`/api/registrations/${encodeURIComponent(registrationId)}/resend-otp`, {
      method: 'POST',
    }),

  verifyRegistration: (registrationId: string, otp: string) =>
    request<CustomerResponse>(`/api/registrations/${encodeURIComponent(registrationId)}/verify`, {
      method: 'POST',
      body: { otp },
    }),

  requestLoginOtp: (accountNumber: string) =>
    request<MessageResponse>('/api/auth/otp', { method: 'POST', body: { accountNumber } }),

  login: (accountNumber: string, otp: string) =>
    request<TokenResponse>('/api/auth/login', { method: 'POST', body: { accountNumber, otp } }),

  me: (token: string) => request<CustomerResponse>('/api/accounts/me', { token }),

  examResults: (token: string) => request<ExamResult[]>('/api/accounts/me/exam-results', { token }),

  courseLevels: () => request<string[]>('/api/course-levels'),

  courses: (level: string) => request<string[]>(`/api/courses?level=${encodeURIComponent(level)}`),

  college: () => request<College>('/api/college'),

  states: () => request<Option[]>('/api/states'),

  cities: (stateId: number) => request<Option[]>(`/api/states/${stateId}/cities`),
}

export function errorMessage(error: unknown): string {
  if (error instanceof Error) return error.message
  return 'Something went wrong. Please try again.'
}
