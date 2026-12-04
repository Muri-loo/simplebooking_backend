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

Docker must be installed. The scripts use the current user's Docker access when available, or
`sudo docker` otherwise. They authenticate to Artifact Registry using the active `gcloud` account.
The existing Artifact Registry repository (`simplebooking`) and `TURNSTILE_SECRET_KEY` secret
must be present in each project. The Cloud Run service account needs
`roles/secretmanager.secretAccessor` on that secret.

Both scripts set `FIREBASE_STORAGE_BUCKET` to `<project-id>.firebasestorage.app`. This is required
for resolving `gs://` image paths into signed URLs. V4 URL signing uses the IAM `signBlob` API, so
the scripts grant `roles/iam.serviceAccountTokenCreator` to the default compute service account on
itself. IAM changes can take a minute to propagate after the first deploy.

For production, optionally set `CORS_ALLOWED_ORIGINS` before running the script. If not set, the
application defaults in `application.properties` are used. Swagger is explicitly disabled in
production.
