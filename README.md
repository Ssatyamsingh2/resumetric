# ResuMetric

AI-assisted resume scoring and job-matching app. Upload a resume (PDF/DOCX),
Gemini scores it and gives structured feedback, and Adzuna surfaces matching
job listings based on the skills it detects.

Built by Satyam Singh — Java Full Stack (Spring Boot + React + MySQL).

## Stack

- **Backend:** Spring Boot 3, Spring Security (JWT, stateless), Spring Data JPA, MySQL
- **AI scoring:** Google Gemini (`generateContent`, structured JSON output)
- **Email:** Brevo transactional email API (verification links)
- **Job matching:** Adzuna Jobs API
- **Frontend:** React 18 + Vite, React Router, Axios

## Why this design

- **JWT, not sessions** — stateless auth so the API can scale horizontally later; the filter (`JwtAuthFilter`) validates the token per-request and hydrates the Spring Security context from the DB.
- **Email verification is enforced at login**, not just at signup — `AuthService.login()` rejects unverified accounts, so a stolen/incomplete signup can't be used.
- **Resume text extraction is a separate service** (`ResumeTextExtractor`) from the AI call (`GeminiAnalysisService`) — keeps parsing (PDFBox/POI) and the AI prompt decoupled so either can be swapped without touching the other.
- **Gemini is prompted for strict JSON** (`responseMimeType: application/json`) instead of free text, so the backend never has to regex-parse a paragraph to get a score.
- **Job matching only runs on demand** (`GET /api/resume/{id}/jobs`), not on every analysis — Adzuna calls cost a request quota and most users don't check jobs for every resume version.

## Local setup

### 1. MySQL

Create a database (or let Hibernate do it — `createDatabaseIfNotExist=true` is already set):

```sql
CREATE DATABASE resumetric_db;
```

### 2. Backend — `backend/src/main/resources/application.properties`

Fill in **your own** values:

```properties
spring.datasource.url=jdbc:mysql://localhost:3306/resumetric_db?createDatabaseIfNotExist=true&useSSL=false&serverTimezone=UTC
spring.datasource.username=YOUR_MYSQL_USERNAME
spring.datasource.password=YOUR_MYSQL_PASSWORD

jwt.secret=YOUR_OWN_RANDOM_32+_CHAR_SECRET

brevo.api-key=YOUR_BREVO_API_KEY
brevo.sender-email=you@example.com

gemini.api-key=YOUR_GEMINI_API_KEY

adzuna.app-id=YOUR_ADZUNA_APP_ID
adzuna.app-key=YOUR_ADZUNA_APP_KEY
```

Where to get keys:
- Gemini: https://aistudio.google.com/apikey (free tier)
- Brevo: https://app.brevo.com → Settings → SMTP & API → API Keys
- Adzuna: https://developer.adzuna.com → register an app

Run it:
```bash
cd backend
./mvnw spring-boot:run
```
Backend runs on `http://localhost:8080`.

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
```
Runs on `http://localhost:5173`. If your backend isn't on `localhost:8080`, set `VITE_API_BASE_URL` in a `.env` file.

## API summary

| Method | Endpoint                     | Auth | Purpose                          |
|--------|-------------------------------|------|-----------------------------------|
| POST   | `/api/auth/register`          | No   | Create account, sends verify email |
| GET    | `/api/auth/verify-email`      | No   | Verify email via token             |
| POST   | `/api/auth/login`             | No   | Returns JWT                        |
| POST   | `/api/resume/analyze`         | Yes  | Upload resume, run Gemini analysis |
| GET    | `/api/resume/history`         | Yes  | List past analyses                 |
| GET    | `/api/resume/{id}/jobs`       | Yes  | Adzuna job matches for an analysis |

## What's not built yet (be upfront about this in interviews)

- No password-reset endpoint wired up yet (entity/token support exists, controller doesn't)
- No rate limiting on `/analyze` — a malicious user could burn your Gemini/Adzuna quota
- No refresh tokens — JWT just expires and forces re-login
- No resume file storage (only extracted text is persisted, not the original file)

Don't hide these if asked — naming known gaps is a stronger interview answer than pretending it's finished.
