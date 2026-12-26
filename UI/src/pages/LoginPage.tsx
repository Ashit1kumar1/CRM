import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate, useSearchParams } from 'react-router'
import { api, errorMessage } from '../api.ts'
import { useAuth } from '../auth-context.ts'
import { Alert, Button, Field, OtpInput } from '../components/ui.tsx'
import { useNow } from '../components/time.ts'
import { isValidAccountNumber, isValidOtp } from '../validation.ts'

const RESEND_COOLDOWN_MS = 30_000

export function LoginPage() {
  const { session, signIn } = useAuth()
  const navigate = useNavigate()
  const [params] = useSearchParams()
  const prefilled = params.get('account') ?? ''

  const [accountNumber, setAccountNumber] = useState(isValidAccountNumber(prefilled) ? prefilled : '')
  const [otpSentAt, setOtpSentAt] = useState<number | null>(null)
  const [otp, setOtp] = useState('')
  const [error, setError] = useState('')
  const [notice, setNotice] = useState('')
  const [sending, setSending] = useState(false)
  const [loggingIn, setLoggingIn] = useState(false)
  const now = useNow(otpSentAt !== null)

  if (session) return <Navigate to="/account" replace />

  const cooldown = otpSentAt === null ? 0 : otpSentAt + RESEND_COOLDOWN_MS - now

  async function sendOtp(e?: FormEvent) {
    e?.preventDefault()
    setError('')
    if (!isValidAccountNumber(accountNumber)) {
      setError('Account number must be 12 digits and cannot start with 0.')
      return
    }
    setSending(true)
    try {
      const response = await api.requestLoginOtp(accountNumber)
      setNotice(response.message)
      setOtpSentAt(Date.now())
      setOtp('')
    } catch (err) {
      setError(errorMessage(err))
    } finally {
      setSending(false)
    }
  }

  async function login(e: FormEvent) {
    e.preventDefault()
    setError('')
    if (!isValidOtp(otp)) {
      setError('Enter the 6-digit OTP.')
      return
    }
    setLoggingIn(true)
    try {
      signIn(await api.login(accountNumber, otp))
      navigate('/account', { replace: true })
    } catch (err) {
      setError(errorMessage(err))
      setOtp('')
    } finally {
      setLoggingIn(false)
    }
  }

  const otpRequested = otpSentAt !== null

  return (
    <section className="card">
      <header className="card-header">
        <h1>Log in</h1>
        <p className="muted">Use your account number. We'll email you a one-time password.</p>
      </header>

      {error ? <Alert kind="error">{error}</Alert> : notice ? <Alert kind="info">{notice}</Alert> : null}

      {!otpRequested ? (
        <form onSubmit={sendOtp} noValidate>
          <Field id="account" label="Account number">
            <input
              id="account"
              inputMode="numeric"
              autoComplete="username"
              placeholder="12-digit account number"
              value={accountNumber}
              onChange={(e) => setAccountNumber(e.target.value.replace(/\D/g, '').slice(0, 12))}
              autoFocus
            />
          </Field>
          <Button type="submit" loading={sending} disabled={accountNumber.length !== 12}>
            Send OTP
          </Button>
        </form>
      ) : (
        <form onSubmit={login} noValidate>
          <Field id="account-readonly" label="Account number">
            <input id="account-readonly" value={accountNumber} readOnly autoComplete="username" />
          </Field>
          <Field id="otp" label="One-time password">
            <OtpInput id="otp" value={otp} onChange={setOtp} autoFocus />
          </Field>
          <Button type="submit" loading={loggingIn} disabled={otp.length !== 6}>
            Log in
          </Button>
          <div className="row-between">
            <Button
              variant="link"
              type="button"
              onClick={() => {
                setOtpSentAt(null)
                setNotice('')
                setError('')
                setOtp('')
              }}
            >
              ← Change account
            </Button>
            <Button variant="link" type="button" onClick={() => sendOtp()} loading={sending} disabled={cooldown > 0}>
              {cooldown > 0 ? `Resend OTP in ${Math.ceil(cooldown / 1000)}s` : 'Resend OTP'}
            </Button>
          </div>
        </form>
      )}

      <p className="card-footer muted">
        New here? <Link to="/register">Create an account</Link>
      </p>
    </section>
  )
}
