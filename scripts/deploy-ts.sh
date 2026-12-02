#!/usr/bin/env bash
# Deploy do backend Spring Boot para o ambiente de TESTE (ts).
#
#   ./scripts/deploy-ts.sh [--skip-tests] [--yes]
#
# Projeto : simplebooking-ts-db563
# Serviço : simplebooking-backend-ts   (europe-west1)
# Domínio : ts.api.simplebooking.pt

source "$(dirname "${BASH_SOURCE[0]}")/_common.sh"

PROJECT="simplebooking-ts-db563"
SERVICE="simplebooking-backend-ts"
DOMAIN="ts.api.simplebooking.pt"
SECRET="TURNSTILE_SECRET_KEY"

usage() {
    cat <<EOF
Deploy para TESTE (${PROJECT} / ${SERVICE})

  --skip-tests   Não corre detekt/test antes do deploy
  --yes, -y      Não pede confirmação
  -h, --help     Mostra esta ajuda
EOF
}

parse_flags "$@"

log "Ambiente TESTE"
ensure_tools
ensure_auth
ensure_java
ensure_project_ready "${PROJECT}" "${SECRET}"
run_checks

deploy_service "${PROJECT}" "${SERVICE}" \
    --set-env-vars="^@^FIREBASE_PROJECT_ID=${PROJECT}@CORS_ALLOWED_ORIGINS=http://localhost:5173,https://ts.simplebooking.pt@SWAGGER_ENABLED=${SWAGGER_ENABLED:-false}" \
    --update-secrets="TURNSTILE_SECRET_KEY=${SECRET}:latest"

report "${PROJECT}" "${SERVICE}" "${DOMAIN}"
