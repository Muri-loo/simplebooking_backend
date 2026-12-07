#!/usr/bin/env bash
# Build, push, and deploy the TEST environment using Docker.
#
#   ./scripts/deploy-ts.sh [--skip-tests] [--yes]

source "$(dirname "${BASH_SOURCE[0]}")/_common.sh"

PROJECT="simplebooking-ts-db563"
SERVICE="simplebooking-backend-ts"
SECRET="TURNSTILE_SECRET_KEY"

usage() {
    cat <<EOF
Deploy para TESTE (${PROJECT} / ${SERVICE})

  --skip-tests   Não corre detekt/test durante o build Docker
  --yes, -y      Não pede confirmação
  -h, --help     Mostra esta ajuda
EOF
}

parse_flags "$@"
log "Ambiente TESTE"
ensure_tools
ensure_auth
ensure_docker_access
ensure_project_ready "${PROJECT}" "${SECRET}" "REDIS_PASSWORD"
ensure_storage_signing "${PROJECT}"

if [ "${SKIP_TESTS}" = "true" ]; then
    warn "Testes saltados (--skip-tests)"
fi

SWAGGER_ENABLED="${SWAGGER_ENABLED:-false}"
build_push_deploy "${PROJECT}" "${SERVICE}" "ts.api.simplebooking.pt" "${SWAGGER_ENABLED}" \
    --set-env-vars="^@^FIREBASE_PROJECT_ID=${PROJECT}@FIREBASE_STORAGE_BUCKET=${PROJECT}.firebasestorage.app@CORS_ALLOWED_ORIGINS=http://localhost:5173,https://ts.simplebooking.pt@SWAGGER_ENABLED=${SWAGGER_ENABLED}" \
    --update-secrets="TURNSTILE_SECRET_KEY=${SECRET}:latest,REDIS_PASSWORD=REDIS_PASSWORD:latest"
