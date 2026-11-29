# Deployment guide

Three pieces: a PostgreSQL database, the backend (Docker), the frontend (static site). Free tiers of Neon or Render
(database), Render or Railway (backend) and Vercel or Netlify (frontend) are enough. Do the steps in this order.

## 1. Database
Create a PostgreSQL database (for example on Neon or Render). Note the host, database name, user and password.
The backend creates all tables itself (Flyway) the first time it starts. Production has no demo data.

## 2. Backend
Create a web service from this GitHub repository.
- Root directory: `backend`. Runtime: Docker (uses `backend/Dockerfile`).
- Environment variables:

| Variable | Value |
|---|---|
| `DB_URL` | `jdbc:postgresql://<host>:5432/<database>?sslmode=require` |
| `DB_USERNAME` | database user |
| `DB_PASSWORD` | database password |
| `JWT_SECRET` | a long random string, at least 32 characters (the app will not start without it) |
| `CORS_ALLOWED_ORIGINS` | the frontend URL from step 3, for example `https://ejudiciary.vercel.app` (no trailing slash) |

The service must answer on its public URL, for example `https://ejudiciary-api.onrender.com`. Free services sleep when idle,
so the first request after a pause can take about a minute.

## 3. Frontend
Create a project from the same repository.
- Root directory: `frontend`. Build command: `npm run build`. Output directory: `dist`.
- Environment variable `VITE_API_URL` = the backend URL from step 2 (no trailing slash). Set it before the build.
- `frontend/vercel.json` and `frontend/public/_redirects` make page refreshes work on Vercel and Netlify.
Then put the frontend URL into `CORS_ALLOWED_ORIGINS` on the backend and redeploy the backend.

## 4. First administrator
Production starts with an empty database, so there is no login yet. Create the first admin by running this SQL once on the
database (replace the placeholders; the hash must be a BCrypt hash, for example made at https://bcrypt-generator.com with 10 rounds):
```
insert into user_account (username, password_hash, display_name, role, is_active)
values ('admin', '<bcrypt hash>', 'Administrator', 'ADMIN', true);
insert into admin_profile (user_id, admin_id)
select id, 'ADM-001' from user_account where username = 'admin';
```
Log in as that admin and create every other account in "Manage Users".

## Demo hosting with demo data
For the demonstration you can instead run the backend with `SPRING_PROFILES_ACTIVE=dev` on the host. That uses an H2 file
that is wiped when the host restarts and loads the demo accounts from `docs/demo-data.md`. Use it only for a demo, never for real data.
