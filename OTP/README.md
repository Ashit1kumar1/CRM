# OTP Account Service

Spring Boot 4 / Maven application that:

1. Accepts **name, email, state, city, course and mobile number** (all required).
2. Sends one **OTP to both the mobile number (SMS) and the email**.
3. After the OTP is verified, **saves the customer to the database** and generates a **unique application number**
   (also saved in the database), see [Application number](#application-number).
4. Uses the **application number as the login user** and a **fresh OTP as the password**. A successful login returns
   a JWT bearer token.

## Requirements

- JDK 21+ (built and tested with JDK 27)
- Maven 3.9+

## Run

```powershell
mvn spring-boot:run
```

By default the app uses a file-based H2 database (`./data/otpdb`) and prints OTP SMS and email messages to the
console (`log` provider), so you can try it without SMTP or SMS credentials.

> If Maven cannot download dependencies because `~/.m2/settings.xml` points to an unreachable internal
> repository, run with a settings file that mirrors Maven Central, e.g. `mvn -s settings-central.xml ...`.

## Logging (Log4j2)

Logging uses Log4j2 (`spring-boot-starter-log4j2`; the default Logback is excluded in `pom.xml`). Application code
uses the Log4j API (`org.apache.logging.log4j.LogManager`). The configuration is in
`src/main/resources/log4j2-spring.xml`:

- Console output
- `logs/otp-account-service.log`: all logs; rolls daily or at 10 MB and keeps 30 gzipped files
- `logs/otp-account-service-error.log`: WARN and ERROR only

Change the log folder with `-DLOG_PATH=<dir>` (or the `LOG_PATH` property), and change levels in the
`<Loggers>` section or with `logging.level.<package>=DEBUG` in `application.yml`.

## Swagger / OpenAPI

The app runs on the embedded Tomcat server (port 8080). Once it is running:

- Swagger UI: http://localhost:8080/swagger-ui/index.html
- OpenAPI JSON: http://localhost:8080/v3/api-docs

To call the secured `GET /api/accounts/me` from Swagger UI, log in with `POST /api/auth/login`, click
**Authorize** and paste the returned `accessToken`.

## API

| Step | Method & path | Body | Result |
|---|---|---|---|
| Register | `POST /api/registrations` | `{"name","email","courseLevel","course","mobileNumber","stateId","cityId"}` | `202` + `registrationId`; OTP sent to SMS and email |
| List course levels | `GET /api/course-levels` | – | `200` + levels, e.g. `["UG","PG","Diploma"]` (public) |
| List courses | `GET /api/courses?level=UG` | – | `200` + courses of that level (case-insensitive; all courses without `level`, `[]` for an unknown level) (public) |
| List states | `GET /api/states` | – | `200` + `[{"id","name"}]` sorted by name, from the `states` table (public) |
| List cities of a state | `GET /api/states/{stateId}/cities` | – | `200` + `[{"id","name"}]` sorted by name, from the `cities` table (public; empty for an unknown state) |
| College details | `GET /api/college` | – | `200` + college details shown on the UI's register page (public) |
| Resend registration OTP | `POST /api/registrations/{registrationId}/resend-otp` | – | `202` |
| Verify registration OTP | `POST /api/registrations/{registrationId}/verify` | `{"otp"}` | `200` + customer incl. `accountNumber` (saved to DB) |
| Request login OTP | `POST /api/auth/otp` | `{"accountNumber"}` | `202`; OTP sent to registered SMS and email |
| Login | `POST /api/auth/login` | `{"accountNumber","otp"}` | `200` + `accessToken` (JWT) |
| My account | `GET /api/accounts/me` | `Authorization: Bearer <token>` | `200` + customer |
| My exam results | `GET /api/accounts/me/exam-results` | `Authorization: Bearer <token>` | `200` + my CodeTantra proctored exam results, newest first |
| Admin: sync CodeTantra now | `POST /api/admin/codetantra/sync` | `X-Admin-Api-Key: <key>` | `200` + sync report; `409` disabled/already running; `502` CodeTantra error |
| Admin: sync status | `GET /api/admin/codetantra/status` | `X-Admin-Api-Key: <key>` | `200` + last sync and counts per match status |
| Admin: preview mapping | `GET /api/admin/codetantra/preview` | `X-Admin-Api-Key: <key>` | `200` + first results mapped + first raw result (nothing saved) |
| Admin: imported results | `GET /api/admin/exam-results[?status=MATCHED\|MISMATCH\|NOT_FOUND]` | `X-Admin-Api-Key: <key>` | `200` + latest 500 results |

Errors are returned as RFC 7807 `application/problem+json`.

### Input validation

All inputs are trimmed before validation. Invalid input returns `400` with an `errors` list:

| API | Field | Rule |
|---|---|---|
| Register | `name` | required, 2–100 chars, letters, spaces, `.` `'` `-` |
| Register | `email` | required, valid email, max 254 chars (stored lower-case) |
| Register | `courseLevel` | required, one of `GET /api/course-levels` (case-insensitive) |
| Register | `course` | required, one of `GET /api/courses?level=<courseLevel>` (a course of another level is rejected; saved with the configured spelling) |
| Register | `mobileNumber` | required, `+` + valid ITU country code (e.g. `1`, `44`, `91`, `971`) + **exactly 10 digits**, e.g. `+919876543210`. Spaces, `-`, `.`, `()` are ignored |
| Register | `stateId` | required; an id from `GET /api/states` |
| Register | `cityId` | required; an id from `GET /api/states/{stateId}/cities` of the selected state. The state and city **names** are saved with the customer and returned by `GET /api/accounts/me` |
| Verify / Resend | `registrationId` (path) | must be a UUID |
| Verify, Login | `otp` | required, exactly `app.otp.length` (6) digits |
| Login OTP, Login | `accountNumber` | required application number, 8–32 letters and digits (case-insensitive, e.g. `MHPUUGBBA2027000001`; 12-digit numbers of older accounts still work) |
| All POST bodies | — | must be valid JSON |

```json
{
  "type": "about:blank",
  "title": "Bad Request",
  "status": 400,
  "detail": "Validation failed",
  "instance": "/api/registrations",
  "errors": [
    { "field": "mobileNumber", "message": "Mobile number must be + followed by country code and 10-digit number (e.g. +919876543210)" },
    { "field": "name", "message": "Name is required" }
  ]
}
```

### Example (PowerShell)

```powershell
$u = 'http://localhost:8080'
$state = (Invoke-RestMethod "$u/api/states") | Where-Object name -eq 'Bihar'
$city  = (Invoke-RestMethod "$u/api/states/$($state.id)/cities") | Where-Object name -eq 'Patna'
$r = Invoke-RestMethod -Method Post "$u/api/registrations" -ContentType 'application/json' `
     -Body "{`"name`":`"Ashit`",`"email`":`"ashit@example.com`",`"course`":`"MBA`",`"mobileNumber`":`"+919812345678`",`"stateId`":$($state.id),`"cityId`":$($city.id)}"
# read the OTP from the console log (or your phone/email when real providers are configured)
$c = Invoke-RestMethod -Method Post "$u/api/registrations/$($r.registrationId)/verify" -ContentType 'application/json' -Body '{"otp":"123456"}'
Invoke-RestMethod -Method Post "$u/api/auth/otp" -ContentType 'application/json' -Body "{`"accountNumber`":`"$($c.accountNumber)`"}"
$t = Invoke-RestMethod -Method Post "$u/api/auth/login" -ContentType 'application/json' -Body "{`"accountNumber`":`"$($c.accountNumber)`",`"otp`":`"654321`"}"
Invoke-RestMethod "$u/api/accounts/me" -Headers @{ Authorization = "Bearer $($t.accessToken)" }
```

## Security behaviour

- OTPs are 6 digits from `SecureRandom`, stored only as **BCrypt hashes**, **single-use**, valid for **5 minutes**,
  and locked after **5 wrong attempts**. A **30 s cooldown** applies between OTP requests.
- Customer data is **not** written to `customers` until the OTP is verified. Unverified registrations are kept in
  `pending_registrations` and expire after 30 minutes. A scheduled job purges expired data.
- Application numbers are unique: each state/city/course/year sequence row is locked while a number is taken, and a
  unique DB constraint backs it up. Email and mobile number are also unique per customer.
- The login-OTP endpoint gives the same response for unknown application numbers to prevent account enumeration.

## Application number

The application number (API field `accountNumber`) is the login user name. It is built as

```
State code + City code + Level code + Course code + Academic year + Sequence
   MH           PU          UG           BBA            2027         000001     = MHPUUGBBA2027000001
```

| Part | Rule | Where to change it |
|---|---|---|
| State code | 2 letters, standard code (MH, BR, DL, …) | `code:` per state in `src/main/resources/seed/locations.yml`; for an existing DB: `UPDATE states SET code='XX' WHERE name='…'` |
| City code | 2 letters, unique within the state, derived from the name (Pune → PU, Navi Mumbai → NM; on a clash the next free pair, e.g. Nashik → NS) | `UPDATE cities SET code='XY' WHERE name='…'` (a city added with SQL gets a code automatically) |
| Level code | 1–3 letters/digits from the course level chosen in the UI: UG, PG, DIP (Diploma) | `code:` per level under `app.course-levels` |
| Course code | 1–6 letters/digits: the course's letters and digits (BBA, B.Com → BCOM) unless set under `app.course-codes` (B.Tech CSE → BTCSE) | `app.course-codes` in `application.yml` or `config/courses.yml` (longer names must be listed) |
| Academic year | `app.application-number.academic-year` if set; otherwise the current year, or next year from `next-session-from-month` (default 9 = September) onwards, so Dec 2026 → 2027 | `app.application-number.*` |
| Sequence | 6 digits, starts at 000001 for every state + city + level + course + year combination (table `application_sequences`) | – |

Codes are fixed when the registration OTP is sent. Changing a code affects new registrations only; existing
customers keep their numbers. At startup the app widens `customers.account_number` (to 32) and
`application_sequences.prefix` (to 24) in an existing database, because Hibernate `ddl-auto: update` adds columns but
never resizes them (`config/SchemaUpgrades.java`).

## Configuration

All settings are in `src/main/resources/application.yml` and can be overridden with environment variables.

| Variable | Purpose |
|---|---|
| `JWT_SECRET` | Base64 HMAC key (≥ 32 bytes). **Must** be set in production and be identical on every instance. If unset, a random key is generated at startup (logins end on restart). |
| `EMAIL_PROVIDER` | `log` (default) or `smtp` |
| `MAIL_HOST`, `MAIL_PORT`, `MAIL_USERNAME`, `MAIL_PASSWORD`, `MAIL_FROM` | SMTP settings (e.g. Gmail app password) |
| `SMS_PROVIDER` | `log` (default), `smsgate` (free, Android phone) or `twilio` |
| `ADMIN_API_KEY` | Key for the `/api/admin/**` endpoints (header `X-Admin-Api-Key`). Unset = admin API disabled. |
| `CODETANTRA_ENABLED`, `CODETANTRA_BASE_URL`, `CODETANTRA_API_KEY`, `CODETANTRA_RESULTS_PATH`, `CODETANTRA_AUTH_HEADER`, `CODETANTRA_AUTH_SCHEME` | CodeTantra exam results import (see below) |
| `SMSGATE_URL`, `SMSGATE_USERNAME`, `SMSGATE_PASSWORD` | SMSGate gateway URL and credentials |
| `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER` | Twilio SMS credentials |
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Used with the `mysql` profile |

Use MySQL instead of H2:

```powershell
$env:DB_PASSWORD='secret'; mvn spring-boot:run "-Dspring-boot.run.profiles=mysql"
```

To plug in another SMS gateway, implement `notification.SmsSender` and register it as a bean.

### Courses

The courses offered at registration are configured, not hard-coded, grouped by course level (the UI shows a level
dropdown, then the courses of that level). Edit `config/courses.yml` (in the folder you start the app from) and
save — **no restart needed**; the change is applied within a few seconds:

```yaml
app:
  course-levels:
    - level: UG
      code: UG                 # goes into the application number
      courses: [BBA, BCA, B.Com, B.Tech CSE]
    - level: PG
      code: PG
      courses: [MBA, MCA, M.Tech]
    - level: Diploma
      code: DIP
      courses: [D.Pharm, Diploma in Civil Engineering]
  course-codes:                # only for names whose letters/digits exceed 6 characters
    B.Tech CSE: BTCSE
    Diploma in Civil Engineering: DCE
```

- The list order is the order shown in the UI dropdowns and returned by `GET /api/course-levels` / `GET /api/courses`.
- A level needs at least one course; a course may belong to one level only. A level `code` is 1–3 letters/digits and
  unique (default: the first 3 letters/digits of the level name).
- Each entry: 2–100 chars, letters, digits, spaces and `. & ( ) + # / , ' -`. Duplicates (ignoring case) are dropped.
  An invalid entry or an empty list stops the app at startup with a clear error.
- The file is checked every 2 seconds (`app.courses-reload-interval`, default `PT2S`). The log shows
  `Reloaded N courses ...`. If an edit is invalid (bad YAML, bad entry, empty list) it is logged as an error and
  ignored: the last good list stays in use until you fix the file.
- If `config/courses.yml` is missing at startup, the default list in `application.yml` is used. If it is deleted while
  the app is running, the current list stays in use until the next restart.
- Removing a course does not change existing accounts that already have it.

### College details

The college details shown beside the registration form in the UI (name, logo, headline, accreditations,
highlights, featured programs, contact and brand colours) come from `config/college.yml` via `GET /api/college`.
Every field is documented in that file.

- Like the courses file, it is checked every 2 seconds (`app.college-reload-interval`) and applied without a restart;
  refresh the browser to see the change. An invalid edit is logged as an error and ignored.
- `name` is required. Colours must be `#RRGGBB`. `logo-url` must be `https://...` or `/file.png` (a file in the UI's
  `public` folder). Use a dark `theme.primary` so the white text and button labels stay readable.
- `featured-courses` picks which offered courses appear as program tiles; entries not in `courses.yml` are skipped,
  and an empty list shows every offered course.
- These details are only for display, so a missing or invalid file never stops the app: placeholder details are shown
  instead, and the log says why.

### States and cities

The State and City dropdowns are read from the database tables `states (id, name)` and
`cities (id, name, state_id)`. The DB is the source of truth:

- On startup, if the `states` table is **empty**, it is seeded from `src/main/resources/seed/locations.yml`
  (all 28 states and 8 union territories of India with their major cities). The log shows
  `Seeded N states and M cities ...`. If the table already has rows, the file is ignored, so your DB edits are kept.
- Use another seed file with `app.locations.seed-file` (e.g. `file:config/locations.yml`).
- Add, rename or remove values directly in the DB — **no restart needed**; the next page load shows them:

```sql
INSERT INTO cities (name, state_id) SELECT 'Rajgir', id FROM states WHERE name = 'Bihar';
INSERT INTO states (name) VALUES ('New State');
```

  With H2, connect any SQL client (e.g. DBeaver or the H2 shell) to `jdbc:h2:file:./data/otpdb;AUTO_SERVER=TRUE`
  (user `sa`, empty password) — `AUTO_SERVER` lets it connect while the app is running. With MySQL, use your usual client.
- Customers store the state/city **names** at registration time, so later DB edits don't change existing accounts.
  State and City are required for new registrations; accounts created before they were added show `—` (null).

### Real OTP delivery (email + SMS)

By default OTPs are only written to the log. To send them to the user's real mobile and inbox:

```powershell
.\setup-real-otp.ps1   # prompts for Gmail address + App Password and the SMS provider credentials (typed hidden)
# then restart the app
```

The script writes `config/secrets.properties` (git-ignored, readable only by your Windows user), which the app imports
on start-up; environment variables with the same names still take precedence. The start-up log shows the active
channels, e.g. `OTP delivery channels: SMS via TwilioSmsSender, email via SmtpEmailSender`. Registration succeeds when
at least one channel delivers; a failure on a channel is logged as `Failed to send OTP ...`.

SMS providers (`SMS_PROVIDER`):

| Provider | Cost | How |
|---|---|---|
| `smsgate` | Free (open source) | [SMSGate](https://sms-gate.app) app on an Android phone sends the SMS from its own SIM. Cloud mode (`https://api.sms-gate.app/3rdparty/v1`) or Local Server mode (`http://<phone-ip>:8080`). Variables: `SMSGATE_URL`, `SMSGATE_USERNAME`, `SMSGATE_PASSWORD`. |
| `twilio` | Paid | Variables: `TWILIO_ACCOUNT_SID`, `TWILIO_AUTH_TOKEN`, `TWILIO_FROM_NUMBER`. |
| `log` | — | Default; OTP is only written to the log. |

Notes: SMSGate messages count against the phone's SIM plan, and the phone must stay on with the app running. A Twilio
**trial** account can only text numbers verified in the Twilio console, and prefixes messages with
"Sent from your Twilio trial account".

## CodeTantra proctored exam results

Results of proctored exams taken on CodeTantra are imported into the `exam_results` table and shown to the student on
*My account* (`GET /api/accounts/me/exam-results`).

- **Sync:** every `app.codetantra.sync-interval` (30 min) when `CODETANTRA_ENABLED=true`, or on demand with
  `POST /api/admin/codetantra/sync`. Each sync asks only for results changed since the previous successful one (minus
  5 minutes overlap); re-imported results are updated, never duplicated (unique on `source` + CodeTantra attempt id).
- **Matching:** by email (case-insensitive) **and** mobile number (10-digit numbers get `+91`). If CodeTantra sends
  both, both must belong to the same registered student → `MATCHED`; if they belong to different students or only one
  is registered → `MISMATCH` (review via `GET /api/admin/exam-results?status=MISMATCH`); neither registered →
  `NOT_FOUND`, re-checked after every sync so students who register later get their results.
- **Configuration:** CodeTantra publishes no API documentation, so endpoint, auth, paging and field locations are all
  settings (`app.codetantra` in `application.yml`; override in `config/codetantra.yml`, template in the deployment
  bundle). Field locations are JSON Pointers into one result, e.g. `mapping.email: /student/email`. Secrets:
  `CODETANTRA_BASE_URL`, `CODETANTRA_API_KEY` (sent as `Authorization: Bearer <key>` by default).
  `GET /api/admin/codetantra/preview` fetches the first page without saving and shows the mapped values next to the
  raw JSON — use it to get the mapping right before enabling the sync.
- **Admin API** (`/api/admin/**`) needs header `X-Admin-Api-Key` = `ADMIN_API_KEY`; without that variable the admin
  API is disabled. Student tokens do not work there.

## Tests

```powershell
mvn test
```

## Load testing

The Gatling project in `load-test/` runs the full journey per virtual user: courses + college → register → verify OTP →
request login OTP → log in → `GET /api/accounts/me`. `run-loadtest.ps1` starts the app on separate ports (8081+) with the
`loadtest` profile, which uses a separate throw-away database, never sends real email or SMS (OTPs go to a file that
only the test reads), and refuses to start if it would point at the normal database. Your app on 8080 is not touched.

```powershell
mvn -DskipTests package           # build the jar first
cd load-test
.\run-loadtest.ps1 -Smoke         # 5 -> 10 users, ~30 s, checks the setup
.\run-loadtest.ps1                # 50 -> 200 -> 500 concurrent users, ~5 min
.\run-loadtest.ps1 -Instances 3   # same load spread over 3 instances
```

The run passes if errors are under 1% and p95 is under 2 s. The HTML report is in `load-test/target/gatling/`, and the
script prints the app's CPU and memory at the end.

### Results (1 instance, laptop, Gatling on the same machine, H2)

| Run | Requests | Errors | p50 | p95 | Mean throughput |
|---|---|---|---|---|---|
| Before the connection-pool fix | – | 18.6% (500s, timeouts) | – | 58.6 s | collapsed at 50 users |
| After the fix | 59,339 | 0% | 622 ms | 3.27 s | 213 req/s (app CPU avg 60%) |

The first run found a real bug: `OtpService.verify` opens its own transaction (`REQUIRES_NEW`) but was called inside
the registration transaction, so every verify held 2 of the 10 pooled connections and the pool deadlocked under load.
Registration and login now verify the OTP outside any transaction and send email/SMS only after the database commit;
`SingleConnectionPoolTest` keeps it fixed. With 0 errors at 500 users, the remaining limit is CPU: every OTP is hashed
with BCrypt (about 4 hashes per journey), so p95 rises above 2 s at the 500-user step.

### Scaling out

- **More instances:** the app is stateless (JWT auth), so add instances behind a load balancer. All instances must
  share the same `JWT_SECRET` and the same database. Use MySQL (`mysql` profile), not the file-based H2.
- **Docker:** `deploy/docker-compose.yml` runs MySQL, 3 app replicas and an nginx load balancer on port 8080.
  Copy `deploy/.env.example` to `deploy/.env`, fill it in, then `cd deploy; docker compose up -d --build`. This setup
  is not tested yet.
- **Tuning:** keep the database pool (`spring.datasource.hikari.maximum-pool-size`, default 10) in line with the
  database's connection limit across all instances. Never call a `REQUIRES_NEW` method from inside a transaction.
- **Before production:** replace `ddl-auto: update` with Flyway migrations, and make the expired-data cleanup job (every 10 minutes) run on
  one instance only (for example with ShedLock).

