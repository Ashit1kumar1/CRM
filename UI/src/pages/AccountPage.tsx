import { useEffect, useState } from 'react'
import { ApiError, api, errorMessage, type CustomerResponse } from '../api.ts'
import { useAuth } from '../auth-context.ts'
import { Alert, Button } from '../components/ui.tsx'

export function AccountPage() {
  const { session, signOut } = useAuth()
  const [customer, setCustomer] = useState<CustomerResponse | null>(null)
  const [error, setError] = useState('')

  const token = session?.token

  useEffect(() => {
    if (!token) return
    let cancelled = false
    api
      .me(token)
      .then((c) => {
        if (!cancelled) setCustomer(c)
      })
      .catch((err: unknown) => {
        if (cancelled) return
        if (err instanceof ApiError && err.status === 401) signOut()
        else setError(errorMessage(err))
      })
    return () => {
      cancelled = true
    }
  }, [token, signOut])

  return (
    <section className="card card-wide">
      <header className="card-header row-between">
        <div>
          <h1>My account</h1>
          <p className="muted">You are logged in with a one-time password.</p>
        </div>
        <Button variant="secondary" type="button" onClick={signOut}>
          Log out
        </Button>
      </header>

      {error ? <Alert kind="error">{error}</Alert> : null}

      {customer ? (
        <dl className="details">
          <dt>Application number</dt>
          <dd className="mono">{customer.accountNumber}</dd>
          <dt>Name</dt>
          <dd>{customer.name}</dd>
          <dt>Email</dt>
          <dd>{customer.email}</dd>
          <dt>Course</dt>
          <dd>{customer.courseLevel ? ` (${customer.courseLevel})` : customer.course}</dd>
          <dt>Mobile number</dt>
          <dd>{customer.mobileNumber}</dd>
          <dt>State</dt>
          <dd>{customer.state ?? '—'}</dd>
          <dt>City</dt>
          <dd>{customer.city ?? '—'}</dd>
          <dt>Member since</dt>
          <dd>{new Date(customer.createdAt).toLocaleString()}</dd>
        </dl>
      ) : !error ? (
        <p className="muted">Loading your details…</p>
      ) : null}
    </section>
  )
}
