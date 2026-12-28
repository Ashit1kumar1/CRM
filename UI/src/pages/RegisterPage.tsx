import { useCallback, useEffect, useState, type FormEvent } from 'react'
import { Link, useNavigate } from 'react-router'
import { ApiError, api, errorMessage, type CustomerResponse, type Option } from '../api.ts'
import { Alert, Button, Field, OtpInput } from '../components/ui.tsx'
import { CollegeLayout } from '../components/CollegeLayout.tsx'
import { formatDuration, useNow } from '../components/time.ts'
import {
  COUNTRY_CODES,
  isValidOtp,
  normalizeSpaces,
  toMobileNumber,
  validateRegistration,
  type RegistrationErrors,
  type RegistrationForm,
} from '../validation.ts'

const RESEND_COOLDOWN_MS = 30_000

type Step =
  | { kind: 'details' }
  | { kind: 'otp'; registrationId: string; otpExpiresAt: number; sentAt: number; email: string; message: string }
  | { kind: 'done'; customer: CustomerResponse }

const EMPTY_FORM: RegistrationForm = {
  name: '',
  email: '',
  courseLevel: '',
  course: '',
  countryCode: '+91',
  mobile: '',
  stateId: '',
  cityId: '',
}

type LevelsState = { kind: 'loading' } | { kind: 'ready'; list: string[] } | { kind: 'error'; message: string }
type CoursesState =
  | { kind: 'idle' }
  | { kind: 'loading' }
  | { kind: 'ready'; list: string[] }
  | { kind: 'error'; message: string }
type OptionsState = { kind: 'idle' } | { kind: 'loading' } | { kind: 'ready'; list: Option[] } | { kind: 'error'; message: string }

export function RegisterPage() {
  const [step, setStep] = useState<Step>({ kind: 'details' })
  return <CollegeLayout>{renderStep(step, setStep)}</CollegeLayout>
}

function renderStep(step: Step, setStep: (step: Step) => void) {
  if (step.kind === 'details') {
    return (
      <DetailsStep
        onSent={(registrationId, otpExpiresAt, email, message) =>
          setStep({ kind: 'otp', registrationId, otpExpiresAt, sentAt: Date.now(), email, message })
        }
      />
    )
  }
  if (step.kind === 'otp') {
    return (
      <OtpStep
        step={step}
        onResent={(otpExpiresAt, message) => setStep({ ...step, otpExpiresAt, sentAt: Date.now(), message })}
        onVerified={(customer) => setStep({ kind: 'done', customer })}
        onBack={() => setStep({ kind: 'details' })}
      />
    )
  }
  return <DoneStep customer={step.customer} />
}

function DetailsStep({
  onSent,
}: {
  onSent: (registrationId: string, otpExpiresAt: number, email: string, message: string) => void
}) {
  const [form, setForm] = useState<RegistrationForm>(EMPTY_FORM)
  const [errors, setErrors] = useState<RegistrationErrors>({})
  const [serverError, setServerError] = useState('')
  const [loading, setLoading] = useState(false)
  const [levels, setLevels] = useState<LevelsState>({ kind: 'loading' })
  const [courses, setCourses] = useState<CoursesState>({ kind: 'idle' })
  const [coursesAttempt, setCoursesAttempt] = useState(0)

  const fetchLevels = useCallback(() => {
    setLevels({ kind: 'loading' })
    api
      .courseLevels()
      .then((list) => setLevels({ kind: 'ready', list }))
      .catch((error: unknown) => setLevels({ kind: 'error', message: errorMessage(error) }))
  }, [])

  useEffect(fetchLevels, [fetchLevels])

  useEffect(() => {
    if (!form.courseLevel) {
      setCourses({ kind: 'idle' })
      return
    }
    let current = true
    setCourses({ kind: 'loading' })
    api
      .courses(form.courseLevel)
      .then((list) => current && setCourses({ kind: 'ready', list }))
      .catch((error: unknown) => current && setCourses({ kind: 'error', message: errorMessage(error) }))
    return () => {
      current = false
    }
  }, [form.courseLevel, coursesAttempt])

  const [states, setStates] = useState<OptionsState>({ kind: 'loading' })
  const [cities, setCities] = useState<OptionsState>({ kind: 'idle' })

  const fetchStates = useCallback(() => {
    setStates({ kind: 'loading' })
    api
      .states()
      .then((list) => setStates({ kind: 'ready', list }))
      .catch((error: unknown) => setStates({ kind: 'error', message: errorMessage(error) }))
  }, [])

  useEffect(fetchStates, [fetchStates])

  useEffect(() => {
    if (!form.stateId) {
      setCities({ kind: 'idle' })
      return
    }
    let current = true
    setCities({ kind: 'loading' })
    api
      .cities(Number(form.stateId))
      .then((list) => current && setCities({ kind: 'ready', list }))
      .catch((error: unknown) => current && setCities({ kind: 'error', message: errorMessage(error) }))
    return () => {
      current = false
    }
  }, [form.stateId])

  function selectState(stateId: string) {
    if (form.stateId === stateId) return
    setForm((f) => ({ ...f, stateId, cityId: '' }))
    setErrors((e) => ({ ...e, stateId: undefined, cityId: undefined }))
  }

  function selectCourseLevel(courseLevel: string) {
    if (form.courseLevel === courseLevel) return
    setForm((f) => ({ ...f, courseLevel, course: '' }))
    setErrors((e) => ({ ...e, courseLevel: undefined, course: undefined }))
  }

  const update = (key: keyof RegistrationForm) => (value: string) => {
    if (form[key] === value) return
    setForm((f) => ({ ...f, [key]: value }))
    const errorKey = key === 'mobile' || key === 'countryCode' ? 'mobileNumber' : key
    setErrors((e) => ({ ...e, [errorKey]: undefined }))
  }

  async function submit(e: FormEvent) {
    e.preventDefault()
    setServerError('')
    const found = validateRegistration(form)
    setErrors(found)
    if (Object.keys(found).length > 0) return

    setLoading(true)
    try {
      const email = form.email.trim()
      const response = await api.register({
        name: normalizeSpaces(form.name),
        email,
        courseLevel: form.courseLevel,
        course: form.course,
        mobileNumber: toMobileNumber(form.countryCode, form.mobile),
        stateId: Number(form.stateId),
        cityId: Number(form.cityId),
      })
      onSent(response.registrationId, Date.parse(response.otpExpiresAt), email, response.message)
    } catch (error) {
      if (error instanceof ApiError && Object.keys(error.fieldErrors).length > 0) {
        setErrors(error.fieldErrors as RegistrationErrors)
      }
      setServerError(errorMessage(error))
    } finally {
      setLoading(false)
    }
  }

  return (
    <section className="card">
      <header className="card-header">
        <h1>Register your account</h1>
        <p className="muted">We'll send a one-time password to verify your email.</p>
      </header>

      {serverError ? <Alert kind="error">{serverError}</Alert> : null}

      <form onSubmit={submit} noValidate>
        <p className="muted small required-note">
          All fields are required (<span className="required-mark">*</span>).
        </p>
        <Field id="name" label="Full name" error={errors.name} required>
          <input
            id="name"
            autoComplete="name"
            value={form.name}
            onChange={(e) => update('name')(e.target.value)}
            aria-invalid={!!errors.name}
            aria-required="true"
            maxLength={100}
            autoFocus
          />
        </Field>

        <Field id="email" label="Email" error={errors.email} required>
          <input
            id="email"
            type="email"
            autoComplete="email"
            value={form.email}
            onChange={(e) => update('email')(e.target.value)}
            aria-invalid={!!errors.email}
            aria-required="true"
            maxLength={254}
          />
        </Field>

        <div className="field-row">
          <Field
            id="state"
            label="State"
            required
            error={errors.stateId ?? (states.kind === 'error' ? states.message : undefined)}
          >
            <select
              id="state"
              value={form.stateId}
              onChange={(e) => selectState(e.target.value)}
              aria-invalid={!!errors.stateId || states.kind === 'error'}
              aria-required="true"
              disabled={states.kind !== 'ready' || states.list.length === 0}
            >
              <option value="" disabled>
                {states.kind === 'loading'
                  ? 'Loading states…'
                  : states.kind === 'error'
                    ? 'States unavailable'
                    : states.kind === 'ready' && states.list.length === 0
                      ? 'No states available'
                      : 'Select a state'}
              </option>
              {states.kind === 'ready'
                ? states.list.map((s) => (
                    <option key={s.id} value={s.id}>
                      {s.name}
                    </option>
                  ))
                : null}
            </select>
            {states.kind === 'error' ? (
              <Button variant="link" type="button" onClick={fetchStates}>
                Retry loading states
              </Button>
            ) : null}
          </Field>

          <Field
            id="city"
            label="City"
            required
            error={errors.cityId ?? (cities.kind === 'error' ? cities.message : undefined)}
          >
            <select
              id="city"
              value={form.cityId}
              onChange={(e) => update('cityId')(e.target.value)}
              aria-invalid={!!errors.cityId || cities.kind === 'error'}
              aria-required="true"
              disabled={cities.kind !== 'ready' || cities.list.length === 0}
            >
              <option value="" disabled>
                {cities.kind === 'idle'
                  ? 'Select a state first'
                  : cities.kind === 'loading'
                    ? 'Loading cities…'
                    : cities.kind === 'error'
                      ? 'Cities unavailable'
                      : cities.list.length === 0
                        ? 'No cities listed'
                        : 'Select a city'}
              </option>
              {cities.kind === 'ready'
                ? cities.list.map((c) => (
                    <option key={c.id} value={c.id}>
                      {c.name}
                    </option>
                  ))
                : null}
            </select>
          </Field>
        </div>

        <div className="field-row">
          <Field
            id="courseLevel"
            label="Course level"
            required
            error={errors.courseLevel ?? (levels.kind === 'error' ? levels.message : undefined)}
          >
            <select
              id="courseLevel"
              value={form.courseLevel}
              onChange={(e) => selectCourseLevel(e.target.value)}
              aria-invalid={!!errors.courseLevel || levels.kind === 'error'}
              aria-required="true"
              disabled={levels.kind !== 'ready' || levels.list.length === 0}
            >
              <option value="" disabled>
                {levels.kind === 'loading'
                  ? 'Loading levels…'
                  : levels.kind === 'error'
                    ? 'Levels unavailable'
                    : 'Select UG, PG or Diploma'}
              </option>
              {levels.kind === 'ready'
                ? levels.list.map((l) => (
                    <option key={l} value={l}>
                      {l}
                    </option>
                  ))
                : null}
            </select>
            {levels.kind === 'error' ? (
              <Button variant="link" type="button" onClick={fetchLevels}>
                Retry loading levels
              </Button>
            ) : null}
          </Field>

          <Field
            id="course"
            label="Course"
            required
            error={errors.course ?? (courses.kind === 'error' ? courses.message : undefined)}
          >
            <select
              id="course"
              value={form.course}
              onChange={(e) => update('course')(e.target.value)}
              aria-invalid={!!errors.course || courses.kind === 'error'}
              aria-required="true"
              disabled={courses.kind !== 'ready' || courses.list.length === 0}
            >
              <option value="" disabled>
                {courses.kind === 'idle'
                  ? 'Select a course level first'
                  : courses.kind === 'loading'
                    ? 'Loading courses…'
                    : courses.kind === 'error'
                      ? 'Courses unavailable'
                      : courses.list.length === 0
                        ? 'No courses listed'
                        : 'Select a course'}
              </option>
              {courses.kind === 'ready'
                ? courses.list.map((c) => (
                    <option key={c} value={c}>
                      {c}
                    </option>
                  ))
                : null}
            </select>
            {courses.kind === 'error' ? (
              <Button variant="link" type="button" onClick={() => setCoursesAttempt((n) => n + 1)}>
                Retry loading courses
              </Button>
            ) : null}
          </Field>
        </div>

        <Field
          id="mobile"
          label="Mobile number"
          error={errors.mobileNumber}
          hint="10 digits, without the leading 0"
          required
        >
          <div className="input-group">
            <select
              aria-label="Country code"
              value={form.countryCode}
              onChange={(e) => update('countryCode')(e.target.value)}
            >
              {COUNTRY_CODES.map((c) => (
                <option key={c.code} value={c.code}>
                  {c.label}
                </option>
              ))}
            </select>
            <input
              id="mobile"
              type="tel"
              inputMode="numeric"
              autoComplete="tel-national"
              placeholder="9876543210"
              value={form.mobile}
              onChange={(e) => update('mobile')(e.target.value.replace(/[^\d]/g, '').slice(0, 10))}
              aria-invalid={!!errors.mobileNumber}
              aria-required="true"
            />
          </div>
        </Field>

        <Button type="submit" loading={loading}>
          Send OTP
        </Button>
      </form>

      <p className="card-footer muted">
        Already have an account? <Link to="/login">Log in</Link>
      </p>
    </section>
  )
}

function OtpStep({
  step,
  onResent,
  onVerified,
  onBack,
}: {
  step: Extract<Step, { kind: 'otp' }>
  onResent: (otpExpiresAt: number, message: string) => void
  onVerified: (customer: CustomerResponse) => void
  onBack: () => void
}) {
  const [otp, setOtp] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState(step.message)
  const [verifying, setVerifying] = useState(false)
  const [resending, setResending] = useState(false)
  const now = useNow()

  const remaining = step.otpExpiresAt - now
  const cooldown = step.sentAt + RESEND_COOLDOWN_MS - now

  async function verify(e: FormEvent) {
    e.preventDefault()
    setError('')
    if (!isValidOtp(otp)) {
      setError('Enter the 6-digit OTP.')
      return
    }
    setVerifying(true)
    try {
      onVerified(await api.verifyRegistration(step.registrationId, otp))
    } catch (err) {
      setError(errorMessage(err))
      setOtp('')
    } finally {
      setVerifying(false)
    }
  }

  async function resend() {
    setError('')
    setResending(true)
    try {
      const response = await api.resendRegistrationOtp(step.registrationId)
      onResent(Date.parse(response.otpExpiresAt), response.message)
      setNotice(response.message)
      setOtp('')
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setResending(false)
    }
  }

  return (
    <section className="card">
      <header className="card-header">
        <h1>Verify your email</h1>
        <p className="muted">
          Enter the 6-digit OTP sent to <strong>{step.email}</strong>.
        </p>
      </header>

      {error ? <Alert kind="error">{error}</Alert> : notice ? <Alert kind="info">{notice}</Alert> : null}

      <form onSubmit={verify} noValidate>
        <Field id="otp" label="One-time password">
          <OtpInput id="otp" value={otp} onChange={setOtp} autoFocus />
        </Field>
        <p className={`countdown${remaining <= 0 ? ' expired' : ''}`}>
          {remaining > 0 ? `OTP expires in ${formatDuration(remaining)}` : 'OTP expired. Request a new one.'}
        </p>

        <Button type="submit" loading={verifying} disabled={otp.length !== 6}>
          Verify &amp; create account
        </Button>
      </form>

      <div className="row-between">
        <Button variant="link" type="button" onClick={onBack}>
          ← Edit details
        </Button>
        <Button variant="link" type="button" onClick={resend} loading={resending} disabled={cooldown > 0}>
          {cooldown > 0 ? `Resend OTP in ${Math.ceil(cooldown / 1000)}s` : 'Resend OTP'}
        </Button>
      </div>
    </section>
  )
}

function DoneStep({ customer }: { customer: CustomerResponse }) {
  const navigate = useNavigate()
  const [copied, setCopied] = useState(false)

  async function copy() {
    try {
      await navigator.clipboard.writeText(customer.accountNumber)
      setCopied(true)
    } catch {
      setCopied(false)
    }
  }

  return (
    <section className="card">
      <header className="card-header">
        <div className="success-icon" aria-hidden="true">
          ✓
        </div>
        <h1>Application Number</h1>
        <p className="muted">Welcome, {customer.name}! Use this application number to log in.</p>
      </header>

      <div className="account-number">
        <span>{customer.accountNumber}</span>
        <Button variant="secondary" type="button" onClick={copy}>
          {copied ? 'Copied' : 'Copy'}
        </Button>
      </div>
      <p className="muted small">Your password is a one-time password sent to your email each time you log in.</p>

      <Button type="button" onClick={() => navigate(`/login?account=${encodeURIComponent(customer.accountNumber)}`)}>
        Continue to login
      </Button>
    </section>
  )
}
