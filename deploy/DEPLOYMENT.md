# Deploying the OTP Account Service (backend jar + React UI)

```
OTP-deploy/
├── backend/
│   ├── otp-account-service.jar        Spring Boot microservice (port 8080)
│   ├── start.ps1 / start.sh           run from this folder
│   └── config/
│       ├── courses.yml                course levels + courses (hot-reloaded, no restart)
│       ├── college.yml                college details shown on the register page (hot-reloaded)
│       └── secrets.properties.example SMTP / SMS / JWT settings template
├── ui/                                built React app (static files)
└── nginx/
    ├── otp.conf                       serves ui/ and proxies /api to the jar
    └── proxy_params_otp
```

The browser talks only to nginx. nginx serves the UI files and forwards `/api/*` to the jar on
`127.0.0.1:8080`, so UI and API share one origin (the backend has no CORS configuration and does not need one).

```
Browser ──► nginx :80/:443 ──► /            ui/ (index.html, assets)
                          └──► /api/*       http://127.0.0.1:8080  (otp-account-service.jar)
```

## 1. Backend (jar)

Requirements: **Java 21** (`java -version`).

1. Copy `backend/` to the server, e.g. `C:\otp\backend` or `/opt/otp/backend`.
2. Create the secrets file:
   ```
   copy config\secrets.properties.example config\secrets.properties     (Linux: cp)
   ```
   Fill in the Gmail address + app password and a `JWT_SECRET` (base64, ≥ 32 bytes, the same on every instance).
   Environment variables with the same names override the file. Restrict the file to the service account.
3. Start it **from the backend folder** (it reads `./config` and keeps the H2 database in `./data`):
   ```powershell
   .\start.ps1                     # Windows
   ./start.sh                      # Linux (chmod +x start.sh first)
   ```
4. Check: `curl http://localhost:8080/api/course-levels` → `["UG","PG","Diploma"]`.
   Logs are written to the console and `./logs`.

Options (append to the start command):

| Option | Purpose |
|---|---|
| `--server.port=9090` | other port (also change `proxy_pass` in `nginx/otp.conf`) |
| `--spring.profiles.active=mysql` + env `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | MySQL instead of the file-based H2 database |

Run as a service:

- **Linux (systemd)** – `/etc/systemd/system/otp.service`:
  ```ini
  [Unit]
  Description=OTP Account Service
  After=network.target

  [Service]
  User=otp
  WorkingDirectory=/opt/otp/backend
  ExecStart=/usr/bin/java -Xms256m -Xmx512m -jar otp-account-service.jar
  SuccessExitStatus=143
  Restart=on-failure

  [Install]
  WantedBy=multi-user.target
  ```
  `sudo systemctl daemon-reload && sudo systemctl enable --now otp`
- **Windows** – wrap `java -jar otp-account-service.jar` with NSSM (`nssm install OTP`, startup directory
  `C:\otp\backend`) or WinSW, or a Task Scheduler task "At startup" that runs `start.ps1`.

Back up `backend/data/` (H2) or the MySQL database. Keep only **one** instance on the H2 file database; use MySQL to run
several instances behind a load balancer.

## 2. UI (static files behind nginx)

1. Copy the contents of `ui/` to the web root, e.g. `/var/www/otp-ui` or `C:\otp\ui`.
2. Install nginx and add the site:
   - Linux: copy `nginx/otp.conf` to `/etc/nginx/conf.d/` and `nginx/proxy_params_otp` to `/etc/nginx/`.
   - Windows (nginx.org zip): copy both files to `nginx\conf\`, add `include otp.conf;` inside `http { }` in
     `nginx.conf`, and set `root C:/otp/ui;` (forward slashes).
3. Set `server_name` and `root` in `otp.conf`, then `nginx -t` and reload (`sudo systemctl reload nginx` /
   `nginx -s reload`).
4. Open `http://<server>/register`. Refreshing `/login` or `/account` must still load the page (the `try_files`
   fallback handles this).
5. Use HTTPS in production (OTPs and login tokens travel over this connection), e.g. `sudo certbot --nginx -d your.domain`.
   Open only 80/443 in the firewall; keep 8080 private.

## 3. Rebuilding after code changes

```powershell
# backend jar  -> OTP\target\otp-account-service-0.0.1-SNAPSHOT.jar
cd OTP; mvn -B clean package
# UI           -> UI\dist\
cd UI;  npm ci; npm run build
```

Replace `backend/otp-account-service.jar` and restart the service; replace the files in the web root (no nginx restart
needed). The database is upgraded automatically at startup (Hibernate `ddl-auto: update` plus column widening).

## 4. Changing courses without redeploying

Edit `backend/config/courses.yml` and save. Within ~2 seconds the new levels/courses are served by
`GET /api/course-levels` and `GET /api/courses?level=…`, and the UI shows them on the next page load. The log shows
`Reloaded N courses ...`; an invalid edit is logged and ignored (the last good list stays in use).

```yaml
app:
  course-levels:
    - level: UG
      code: UG              # level code inside the application number, 1–3 letters/digits
      courses: [BBA, BCA, B.Com, B.Sc, BA, B.Tech CSE, B.Tech ECE]
    - level: PG
      code: PG
      courses: [MBA, MCA, M.Com, M.Sc, MA, M.Tech]
    - level: Diploma
      code: DIP
      courses: [D.Pharm, Diploma in Civil Engineering]
  course-codes:             # course code inside the application number; needed when a name has more than 6 letters/digits
    B.Tech CSE: BTCSE
    Diploma in Civil Engineering: DCE
```

Application number = State + City + Level code + Course code + Academic year + Sequence, e.g. `MHPUUGBBA2027000001`.

## 5. CodeTantra proctored exam results

The service imports proctored exam results from CodeTantra every 30 minutes, links each to a registered student by
**email and mobile number**, and shows them on the student's *My account* page. CodeTantra publishes no API docs, so
ask CodeTantra (your account manager / support) for:

1. the API **base URL** and the **results endpoint** path,
2. the **authentication** (header name, scheme, API key),
3. the **paging** and **"changed since"** query parameters,
4. a **sample response** (field names for attempt id, student email/mobile, exam, score, result, proctoring status).

Then:

1. In `backend/config/secrets.properties` set `ADMIN_API_KEY` (long random value), `CODETANTRA_BASE_URL`,
   `CODETANTRA_API_KEY` and, if different, `CODETANTRA_RESULTS_PATH`, `CODETANTRA_AUTH_HEADER`, `CODETANTRA_AUTH_SCHEME`
   (blank scheme = send the key alone, e.g. for `X-API-Key`). Keep `CODETANTRA_ENABLED=false` for now.
2. If CodeTantra's field names differ from the defaults, set `app.codetantra.mapping` (JSON Pointers), `paging` and
   `since-param` in `backend/config/codetantra.yml` (loaded automatically; see `codetantra.yml.example`).
3. Restart and check the mapping without saving anything:
   `curl -H "X-Admin-Api-Key: <key>" http://localhost:8080/api/admin/codetantra/preview`
   — `mapped` must show the email, mobile, exam and score; `rawSample` shows what CodeTantra actually sent.
4. Set `CODETANTRA_ENABLED=true`, restart, and run a first sync:
   `curl -X POST -H "X-Admin-Api-Key: <key>" http://localhost:8080/api/admin/codetantra/sync`
5. Review results that could not be linked:
   `GET /api/admin/exam-results?status=MISMATCH` (email and mobile belong to different students, or only one is
   registered) and `?status=NOT_FOUND` (not registered yet — linked automatically on a later sync once they register).
   `GET /api/admin/codetantra/status` shows the last sync and counts.

`nginx/otp.conf` blocks `/api/admin/` from outside; call the admin API on the server itself (port 8080) or add
`allow <office IP>;` lines above `deny all;`.
