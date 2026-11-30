# Deploy the backend on Hugging Face Spaces (no card needed)

Use this instead of Render when Render asks for a card. Hugging Face runs the `backend/Dockerfile` for free. The database stays on Neon (section 1 of `docs/deployment.md`) and the frontend on Vercel (section 3).

## 1. Neon database
1. Create a free project at neon.tech. Copy host, database, user and password.
2. Your JDBC URL is `jdbc:postgresql://<host>/<database>?sslmode=require`.

## 2. Create the Space
1. Sign up at huggingface.co (free, no card).
2. New Space: name `ejudiciary-api`, SDK **Docker**, template **Blank**, hardware **CPU basic (free)**, visibility Public. The code is public, the secrets are not.
3. Open Settings of the Space, section **Variables and secrets**, add these as **Secrets**:

| Name | Value |
|---|---|
| `DB_URL` | the JDBC URL from step 1 |
| `DB_USERNAME` | Neon user |
| `DB_PASSWORD` | Neon password |
| `JWT_SECRET` | a random string of at least 32 characters |
| `CORS_ALLOWED_ORIGINS` | the Vercel URL, for example `https://ejudiciary.vercel.app` (add it after the frontend is deployed, then restart the Space) |

## 3. Push the backend into the Space
The Space is its own git repository. Its root must contain `Dockerfile`, `pom.xml`, `src` and `README.md`, which is exactly the contents of the `backend` folder. In PowerShell:

```powershell
cd D:\Projects
Remove-Item -Recurse -Force hf-space -ErrorAction SilentlyContinue
Copy-Item -Recurse Court-Management-System\backend hf-space
cd hf-space
git init -b main
git add .
git commit -m "Deploy backend"
git remote add space https://huggingface.co/spaces/<your-hf-username>/ejudiciary-api
git push space main --force
```

When git asks for a password, use a Hugging Face access token with **Write** permission (huggingface.co, Settings, Access Tokens). The username is your Hugging Face username.

The Space then builds the Docker image (about 5 to 10 minutes) and starts. Watch the **Logs** tab. It is ready when the log shows `Started EJudiciaryApplication`.

## 4. Find the URL and test
The API address is `https://<your-hf-username>-ejudiciary-api.hf.space`.
Open `https://<your-hf-username>-ejudiciary-api.hf.space/api/auth/me` in the browser. A JSON error with status 401 means the backend is running.

## 5. Frontend
On Vercel set `VITE_API_URL` to the address above (no trailing slash), deploy, then put the Vercel URL in `CORS_ALLOWED_ORIGINS` and restart the Space (Settings, Restart).

## 6. First administrator
The production profile has no demo users. Create the first admin with the SQL in section 4 of `docs/deployment.md`, using the Neon SQL editor.

## Notes
- A free Space goes to sleep after about 48 hours without visits and wakes on the next request (about a minute). Open it once before a demo.
- To redeploy after a code change, repeat the PowerShell block in section 3.
- If the build fails, copy the last 30 lines of the Logs tab and send them to the team.
