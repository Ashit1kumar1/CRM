# OTP Account Service – Web UI

React 19 + TypeScript + Vite frontend for the Spring Boot **OTP Account Service**
(the sibling `OTP` folder).

## Features

- **Register**: a two-column landing page. The left side shows the college details (name, logo, accreditations,
  headline, program tiles, highlights, admissions banner, contact and brand colours) from `GET /api/college`,
  configured in the backend's `config/college.yml` (no restart needed). The right side is the form: name, email,
  State and City (states load with the page from `GET /api/states`; picking a state, e.g. Bihar, loads its cities
  from `GET /api/states/{id}/cities` — both come from the backend database), Course level (UG / PG / Diploma, loaded
  from `GET /api/course-levels`) and Course (loaded from `GET /api/courses?level=…` once a level is picked; changing the
  level clears the course; both configured in the backend's `config/courses.yml`) and mobile number (country code + 10
  digits). All fields are required (marked with a red *), with the same
  validation rules as the backend. The page then asks for the OTP sent to your email, shows a
  5-minute expiry countdown and lets you resend after 30 seconds. After verification it shows
  your new **application number** (state + city + course level + course + academic year + sequence, e.g. `MHPUUGBBA2027000001`). On narrow screens the two columns stack.
- **Log in**: enter the application number (letters are upper-cased as you type), receive an OTP by email, and log in with it (the OTP is the password).
- **My account**: shows your saved details (`GET /api/accounts/me`, using the JWT returned by login). Log out clears the session.

The JWT is kept in `sessionStorage`, so it is gone when the browser tab closes and expires after 30 minutes.

## Run

1. Start the backend (port 8080):

   ```powershell
   cd OTP
   java -jar target\otp-account-service-0.0.1-SNAPSHOT.jar
   ```

2. Start the UI:

   ```powershell
   cd UI
   npm install      # first time only
   npm run dev
   ```

3. Open http://localhost:5173

The Vite server proxies `/api/*` to the backend, so no CORS setup is needed. To use a
backend on another address, set `VITE_API_TARGET` before starting, e.g.
`$env:VITE_API_TARGET='http://localhost:8081'; npm run dev`.

## Other scripts

| Command           | What it does                                              |
|-------------------|-----------------------------------------------------------|
| `npm run build`   | Type-check and build the production bundle into `dist/`   |
| `npm run preview` | Serve `dist/` on http://localhost:4173 (also proxies `/api`) |
| `npm run lint`    | Lint with oxlint                                           |

## Project layout

```
src/
  api.ts             fetch wrapper + typed backend calls; parses ProblemDetail errors
  validation.ts      client-side rules mirroring the backend ValidationPatterns
  auth-context.ts    auth context + useAuth hook
  AuthProvider.tsx   stores the JWT session and auto-logs out on expiry
  components/        shared UI pieces (Field, Alert, Button, OtpInput, countdown hook) and
                     CollegeLayout (college details beside the register form)
  pages/             RegisterPage, LoginPage, AccountPage
  App.tsx            routes: /register, /login, /account (protected)
```
