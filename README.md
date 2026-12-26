# CRM – OTP Account Service

Student registration and login with one-time passwords.

| Folder | What it is |
|---|---|
| [`OTP/`](OTP/README.md) | Spring Boot 4 / Java 21 REST API. Registers a student (name, email, course, mobile), sends an OTP by email and SMS, and creates a unique 12-digit account number once the OTP is verified. Log in with the account number plus a fresh OTP. Also contains the Gatling load test (`OTP/load-test`) and a Docker Compose scale-out setup (`OTP/deploy`). |
| [`UI/`](UI/README.md) | React 19 + TypeScript + Vite web app for registration, login and the account page. Courses and college details are loaded from the backend's configuration. |

## Quick start

```powershell
# Backend (http://localhost:8080, Swagger UI at /swagger-ui.html)
cd OTP
mvn spring-boot:run

# Frontend (http://localhost:5173)
cd UI
npm install
npm run dev
```

By default OTPs are written to the backend log instead of being sent. See [`OTP/README.md`](OTP/README.md) to configure real
email/SMS delivery (credentials go in the git-ignored `OTP/config/secrets.properties`), set `JWT_SECRET`, or use MySQL.
