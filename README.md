# e-Judiciary: Automated Court Case & Hearing Management System

CS3004 Software Design & Analysis semester project (Kashif and Muhammad Fasih).
A web application where court staff register cases, assign judges and lawyers, schedule hearings, publish daily cause
lists and record outcomes, and where lawyers and litigants follow their own cases.

- Backend: Java 17, Spring Boot 3.3, Spring Security (JWT), JPA/Hibernate, Flyway. H2 for development, PostgreSQL in production.
- Frontend: React 18, Vite, TypeScript.
- Contract and rules: `docs/ARCHITECTURE.md`. Decisions that differ from the deliverables: `docs/decisions.md`.
  Test cases: `docs/test-plan.md`. Demo accounts: `docs/demo-data.md`. Hosting: `docs/deployment.md`.

## Contributors

See [CONTRIBUTORS.md](CONTRIBUTORS.md) for the team members, their roles and who built which part.

## Run it on your computer

You need Java 17, Maven and Node 18 or newer. No database install is needed (development uses an H2 file).

Terminal 1, backend (http://localhost:8080):
```
cd backend
mvn spring-boot:run
```
Terminal 2, frontend (http://localhost:5173):
```
cd frontend
npm install
npm run dev
```
Open http://localhost:5173. Pick a role, then log in with a demo account. Every demo account uses the password
`Password123!`, for example `admin`, `clerk.ayesha`, `judge.malik`, `lawyer.raza`, `lit.ali` (full list in `docs/demo-data.md`).

If port 8080 is taken, start the backend with `SERVER_PORT=8081` and change the proxy target in `frontend/vite.config.ts`.
To get a fresh demo database, stop the backend and delete the folder `backend/data/`.

## Run the tests
```
cd backend && mvn test        # integration tests run on an in-memory H2 database
cd frontend && npm run build  # type-check and production build
```
The same two commands run on every pull request (`.github/workflows/ci.yml`).

## Project layout
```
backend/   Spring Boot app: com.ejudiciary.{auth,user,assignment,cases,hearing,causelist,view,history,common,...}
frontend/  React app: src/features/<module>, src/api (typed client), src/auth, src/routes.tsx
docs/      contract, decisions, test plan, demo data, deployment
```
Backend layers: Controller (HTTP only) -> Service (business rules, transactions) -> Repository (JPA). Every change to a
case also writes an append-only history entry in the same transaction.

## Roles
ADMIN (users, assign judge/lawyer), CLERK (register cases, schedule hearings, cause lists), JUDGE (approve hearings,
record outcomes on own cases), LAWYER and LITIGANT (read-only view of their own cases).
