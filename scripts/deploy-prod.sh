#!/usr/bin/env bash
# Build, push, and deploy the PRODUCTION environment using Docker.
#
#   ./scripts/deploy-prod.sh [--skip-tests] [--yes]

source "$(dirname "${BASH_SOURCE[0]}")/_common.sh"

PROJECT="simplebooking-prod"
SERVICE="simplebookin-backend"
SECRET="TURNSTILE_SECRET_KEY"

usage() {
    cat <<EOF
Deploy para PRODUÇÃO (${PROJECT} / ${SERVICE})

  --skip-tests      Não corre detekt/test durante o build Docker
  --skip-functions  Não faz deploy das Cloud Functions
  --yes, -y         Não pede confirmação (usar em CI)
  -h, --help        Mostra esta ajuda
EOF
}

parse_flags "$@"
log "Ambiente PRODUÇÃO"
ensure_tools
if [ "${SKIP_FUNCTIONS}" != "true" ]; then
    ensure_firebase_tools
fi
ensure_auth
ensure_docker_access
ensure_project_ready "${PROJECT}" "${SECRET}" "REDIS_PASSWORD"
confirm_prod
ensure_storage_signing "${PROJECT}"

ENV_VARS="^@^FIREBASE_PROJECT_ID=${PROJECT}@FIREBASE_STORAGE_BUCKET=${PROJECT}.firebasestorage.app@SWAGGER_ENABLED=false"
if [ -n "${CORS_ALLOWED_ORIGINS:-}" ]; then
    ENV_VARS="${ENV_VARS}@CORS_ALLOWED_ORIGINS=${CORS_ALLOWED_ORIGINS}"
else
    warn "CORS_ALLOWED_ORIGINS não definido — usa os defaults de application.properties"
fi

if [ "${SKIP_TESTS}" = "true" ]; then
    warn "Testes saltados (--skip-tests)"
fi

build_push_deploy "${PROJECT}" "${SERVICE}" "api.simplebooking.pt" "false" \
    --set-env-vars="${ENV_VARS}" \
    --update-secrets="TURNSTILE_SECRET_KEY=${SECRET}:latest,REDIS_PASSWORD=REDIS_PASSWORD:latest"

if [ "${SKIP_FUNCTIONS}" = "true" ]; then
    warn "Functions saltadas (--skip-functions)"
else
    deploy_functions "${PROJECT}"
fi
