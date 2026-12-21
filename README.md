# Smart Exam Backend

Spring Boot backend for the Smart Exam System. This repository is prepared for free deployment on Render with a TiDB Cloud MySQL-compatible database. No secrets are stored in this repository; all credentials are supplied through environment variables.

## Deployment Summary (Render + TiDB Cloud)

1. Create a free TiDB Cloud Starter cluster and note its host, port, username, password, and database name.
2. Push this folder to a GitHub repository.
3. On Render, create a new Web Service from that GitHub repository. Render detects the `Dockerfile` and `render.yaml` automatically.
4. In the Render service settings, add the environment variables listed below.
5. Deploy. Render builds the Docker image and starts the backend.
6. Open `https://YOUR-SERVICE.onrender.com/api/health`. It should return `{"status":"ok"}`.
7. Build the Flutter app with the backend address:
   `flutter build web --dart-define=API_BASE_URL=https://YOUR-SERVICE.onrender.com`
   The same `--dart-define` flag is used for the Android build.
8. After the first deployment, register the first university Admin through the app using the admin secret key, then change that secret key in the database.

Note: Render's free tier sleeps after about 15 minutes without traffic and takes around a minute to wake on the first request. Open the app a few minutes before an exam to wake the backend. Uploaded helping-material files are stored on the service disk, which is not permanent on the free tier; link-based material always works.

## Environment Variables

Set these in the Render dashboard only. Never commit real values to GitHub.

| Variable | Purpose |
| --- | --- |
| `DB_URL` | JDBC URL, for example `jdbc:mysql://HOST:4000/DATABASE?useSSL=true&serverTimezone=Asia/Karachi` |
| `DB_USERNAME` | TiDB Cloud database username |
| `DB_PASSWORD` | TiDB Cloud database password |
| `GROQ_API_KEY` | Groq API key for AI question generation |
| `GROQ_MODEL` | Optional. Defaults to `openai/gpt-oss-120b` |
| `SMART_EXAM_JWT_SECRET` | Long random secret (32+ characters) used to sign login tokens. Required in production, otherwise every restart logs all users out |
| `CORS_ALLOWED_ORIGINS` | Allowed web origin, for example the Vercel app address. Defaults to `*` |
| `TZ` | Set to `Asia/Karachi` so exam start and end times match local time |
| `PORT` | Provided automatically by Render. Do not set manually |

## Local Development

With MySQL running locally, start the backend with:

```powershell
.\mvnw.cmd spring-boot:run
```

Local defaults in `application.properties` point to `smart_exam_db` on localhost. For local AI question generation, set the `GROQ_API_KEY` environment variable before starting.

## Health Check

`GET /api/health` returns `{"status":"ok"}` without authentication and is used by Render to confirm the service is alive.
