import { useEffect, useState, type CSSProperties, type ReactNode } from 'react'
import { api, type College } from '../api.ts'

type CollegeState = { kind: 'loading' } | { kind: 'ready'; college: College } | { kind: 'error' }

/**
 * Two-column landing layout: configurable college details (GET /api/college, from the backend's
 * config/college.yml) on the left and {@code children} (the form card) on the right.
 * Stacks on narrow screens. If the details can't be loaded, only the form is shown.
 */
export function CollegeLayout({ children }: { children: ReactNode }) {
  const [state, setState] = useState<CollegeState>({ kind: 'loading' })

  useEffect(() => {
    let active = true
    api
      .college()
      .then((college) => active && setState({ kind: 'ready', college }))
      .catch(() => active && setState({ kind: 'error' }))
    return () => {
      active = false
    }
  }, [])

  if (state.kind === 'error') return children

  const style =
    state.kind === 'ready'
      ? ({ '--brand': state.college.theme.primary, '--accent': state.college.theme.accent } as CSSProperties)
      : undefined

  return (
    <div className="hero" style={style}>
      {state.kind === 'ready' ? <CollegeInfo college={state.college} /> : <CollegeSkeleton />}
      <div className="hero-form">{children}</div>
    </div>
  )
}

function CollegeInfo({ college }: { college: College }) {
  const { contact } = college
  const hasContact = contact.phone || contact.email || contact.website || contact.address

  return (
    <aside className="hero-info" aria-label={`About ${college.name}`}>
      <div className="college-brand">
        <CollegeLogo name={college.name} url={college.logoUrl} />
        <div>
          <p className="college-name">{college.name}</p>
          {college.subtitle && <p className="college-subtitle">{college.subtitle}</p>}
        </div>
      </div>

      {college.accreditations.length > 0 && (
        <ul className="badges" aria-label="Accreditations">
          {college.accreditations.map((item) => (
            <li key={item}>{item}</li>
          ))}
        </ul>
      )}

      {college.tagline && <p className="hero-tagline">{college.tagline}</p>}
      {college.headline && <h2 className="hero-headline">{college.headline}</h2>}
      {college.description && <p className="hero-description">{college.description}</p>}

      {college.programs.length > 0 && (
        <section aria-label="Programs">
          <h3 className="hero-label">Programs</h3>
          <ul className="program-grid">
            {college.programs.map((program) => (
              <li key={program}>{program}</li>
            ))}
          </ul>
        </section>
      )}

      {college.highlights.length > 0 && (
        <ul className="highlights" aria-label="Highlights">
          {college.highlights.map((item) => (
            <li key={item}>
              <span className="check" aria-hidden="true">
                ✓
              </span>
              {item}
            </li>
          ))}
        </ul>
      )}

      {college.admissionsText && <p className="admissions-pill">{college.admissionsText}</p>}

      {hasContact && (
        <ul className="hero-contact" aria-label="Contact">
          {contact.phone && (
            <li>
              <span aria-hidden="true">☎</span> <a href={`tel:${contact.phone.replace(/[^\d+]/g, '')}`}>{contact.phone}</a>
            </li>
          )}
          {contact.email && (
            <li>
              <span aria-hidden="true">✉</span> <a href={`mailto:${contact.email}`}>{contact.email}</a>
            </li>
          )}
          {contact.website && (
            <li>
              <span aria-hidden="true">🌐</span>{' '}
              <a href={contact.website} target="_blank" rel="noopener noreferrer">
                {contact.website.replace(/^https?:\/\//, '').replace(/\/$/, '')}
              </a>
            </li>
          )}
          {contact.address && (
            <li>
              <span aria-hidden="true">📍</span> {contact.address}
            </li>
          )}
        </ul>
      )}
    </aside>
  )
}

function CollegeLogo({ name, url }: { name: string; url: string | null }) {
  const [failed, setFailed] = useState(false)
  if (url && !failed) {
    return <img className="college-logo" src={url} alt={`${name} logo`} onError={() => setFailed(true)} />
  }
  return (
    <span className="college-logo college-monogram" aria-hidden="true">
      {initials(name)}
    </span>
  )
}

function initials(name: string): string {
  const words = name.split(/\s+/).filter((word) => /^\p{Lu}/u.test(word))
  return (words.length > 0 ? words.slice(0, 3).map((word) => word[0]).join('') : name.slice(0, 1)).toUpperCase()
}

function CollegeSkeleton() {
  return (
    <div className="hero-info" aria-busy="true" aria-label="Loading college details">
      <div className="skeleton" style={{ width: '60%', height: '3rem' }} />
      <div className="skeleton" style={{ width: '40%' }} />
      <div className="skeleton" style={{ width: '85%', height: '2.5rem' }} />
      <div className="skeleton" style={{ width: '75%' }} />
      <div className="skeleton" style={{ width: '90%', height: '5rem' }} />
    </div>
  )
}
