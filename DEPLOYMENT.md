# Docker deployment to Cloud Run

Use the environment-specific scripts from the repository root. Each script builds and tests a
Docker image, pushes it to the existing Artifact Registry repository, then deploys that image to
Cloud Run.

| Script | Environment | GCP project | Cloud Run service |
|---|---|---|---|
| `scripts/deploy-ts.sh` | Test | `simplebooking-ts-db563` | `simplebooking-backend-ts` |
| `scripts/deploy-prod.sh` | Production | `simplebooking-prod` | `simplebookin-backend` |

```bash
./scripts/deploy-ts.sh
SWAGGER_ENABLED=true ./scripts/deploy-ts.sh
./scripts/deploy-prod.sh
```

Production asks for the word `prod` before building. Use `--yes` to skip that prompt in CI.
Both scripts build for `linux/amd64` and run `detekt`, tests, and `bootJar` as part of the Docker
build. Pass `--skip-tests` to skip detekt and tests. The image is tagged with the current UTC time
and Git commit.

`scripts/deploy-prod.sh` also installs the `functions/` dependencies and deploys the `backend`
Firebase Functions codebase to `simplebooking-prod` after the Cloud Run deploy. Pass
`--skip-functions` to deploy only the backend.

Docker must be installed. The scripts use the current user's Docker access when available, or
`sudo docker` otherwise. They authenticate to Artifact Registry using the active `gcloud` account.
The existing Artifact Registry repository (`simplebooking`), the `TURNSTILE_SECRET_KEY` secret and
the `REDIS_PASSWORD` secret must be present in each project. Both scripts bind them to the service
as `secretKeyRef:latest`. The Cloud Run service account needs `roles/secretmanager.secretAccessor`
on those secrets. `REDIS_PASSWORD` is required: without it the Redis client authenticates with an
empty password and every cache call fails with `WRONGPASS`.

Both scripts set `FIREBASE_STORAGE_BUCKET` to `<project-id>.firebasestorage.app`. This is required
for resolving `gs://` image paths into signed URLs. V4 URL signing uses the IAM `signBlob` API, so
the scripts grant `roles/iam.serviceAccountTokenCreator` to the default compute service account on
itself. IAM changes can take a minute to propagate after the first deploy.

For production, optionally set `CORS_ALLOWED_ORIGINS` before running the script. If not set, the
application defaults in `application.properties` are used. Swagger is explicitly disabled in
production.

## Cloud Functions (triggers and scheduled jobs)

The `functions/` folder holds only the server-side Firebase triggers and scheduled jobs; the HTTP
handlers stay in the React app. They are written in TypeScript and deployed with the Firebase CLI.

```bash
cd functions
npm ci
npm run build
```

`firebase.json` runs the build automatically before a deploy. The functions use their own
`backend` codebase so deploying them does not touch the HTTP handlers still deployed from the
React app. `scripts/deploy-prod.sh` already deploys the production functions; to deploy them
manually from the repository root:

```bash
firebase deploy --only functions:backend --project simplebooking-ts-db563
firebase deploy --only functions:backend --project simplebooking-prod
```

Copy `functions/.env.example` to `functions/.env.<project-id>` for the non-secret params
(`WHATSAPP_ORIGINATION_PHONE_NUMBER_ID` has no default and must be set). Set the secrets once per
project with `firebase functions:secrets:set <NAME>`:

- `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` (SES booking emails)
- `SNS_AWS_ACCESS_KEY_ID`, `SNS_AWS_SECRET_ACCESS_KEY` (SMS/WhatsApp reminders)
- `REDIS_PASSWORD` (cache eviction)

