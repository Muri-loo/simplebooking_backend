#!/usr/bin/env bash
# Deploy do backend Spring Boot para PRODUÇÃO.
#
#   ./scripts/deploy-prod.sh [--skip-tests] [--yes]
#
# Projeto : barbershopbooking-ff17d
# Serviço : simplebookin-backend   (europe-west1)
# Domínio : api.simplebooking.pt
#
# CORS: se CORS_ALLOWED_ORIGINS estiver definido no ambiente, é aplicado.
#       Caso contrário o serviço usa os defaults de application.properties.

source "$(dirname "${BASH_SOURCE[0]}")/_common.sh"

PROJECT="barbershopbooking-ff17d"
SERVICE="simplebookin-backend"
DOMAIN="api.simplebooking.pt"
SECRET="TURNSTILE_SECRET_KEY"

usage() {
    cat <<EOF
Deploy para PRODUÇÃO (${PROJECT} / ${SERVICE})

  --skip-tests   Não corre detekt/test antes do deploy
  --yes, -y      Não pede confirmação (usar em CI)
  -h, --help     Mostra esta ajuda
EOF
}

parse_flags "$@"

log "Ambiente PRODUÇÃO"
ensure_tools
ensure_auth
ensure_java
ensure_project_ready "${PROJECT}" "${SECRET}"
run_checks
confirm_prod

ENV_VARS="^@^FIREBASE_PROJECT_ID=${PROJECT}"
if [ -n "${CORS_ALLOWED_ORIGINS:-}" ]; then
    ENV_VARS="${ENV_VARS}@CORS_ALLOWED_ORIGINS=${CORS_ALLOWED_ORIGINS}"
else
    warn "CORS_ALLOWED_ORIGINS não definido — usa os defaults de application.properties"
fi

deploy_service "${PROJECT}" "${SERVICE}" \
    --set-env-vars="${ENV_VARS}" \
    --update-secrets="TURNSTILE_SECRET_KEY=${SECRET}:latest"

report "${PROJECT}" "${SERVICE}" "${DOMAIN}"
