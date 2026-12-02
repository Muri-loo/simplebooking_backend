#!/usr/bin/env bash
# Shared helpers for the deploy scripts. Sourced, never executed directly.

set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

REGION="europe-west1"
MEMORY="512Mi"
CPU="1"
PORT="8080"
CONCURRENCY="80"
TIMEOUT="300"
RUNTIME="17"

log() { printf '\033[0;36m==>\033[0m %s\n' "$*"; }
ok() { printf '\033[0;32m  ✓\033[0m %s\n' "$*"; }
warn() { printf '\033[0;33m  !\033[0m %s\n' "$*" >&2; }
die() {
    printf '\033[0;31m  ✗ %s\033[0m\n' "$*" >&2
    exit 1
}

ensure_tools() {
    command -v gcloud >/dev/null 2>&1 || die "gcloud não encontrado no PATH"
    command -v curl >/dev/null 2>&1 || die "curl não encontrado no PATH"
    command -v python3 >/dev/null 2>&1 || die "python3 não encontrado no PATH"
    [ -x "${REPO_ROOT}/gradlew" ] || die "gradlew não encontrado em ${REPO_ROOT}"
}

ensure_auth() {
    local account
    account="$(gcloud auth list --filter=status:ACTIVE --format='value(account)' 2>/dev/null | head -1)"
    [ -n "${account}" ] || die "Sem sessão gcloud ativa. Corre: gcloud auth login"
    ok "gcloud autenticado como ${account}"
}

ensure_java() {
    if [ -z "${JAVA_HOME:-}" ] || ! "${JAVA_HOME}/bin/java" -version >/dev/null 2>&1; then
        local candidate="${HOME}/.sdkman/candidates/java/current"
        [ -x "${candidate}/bin/java" ] || die "JAVA_HOME não definido e nenhum JDK em ${candidate}"
        export JAVA_HOME="${candidate}"
        export PATH="${JAVA_HOME}/bin:${PATH}"
    fi
    ok "Java: $(java -version 2>&1 | head -1)"
}

# Verifies the target project exists, is ACTIVE, and has the secret the deploy needs.
ensure_project_ready() {
    local project="$1" secret="$2"
    local state
    state="$(gcloud projects describe "${project}" --format='value(lifecycleState)' 2>/dev/null)" \
        || die "Projeto '${project}' inacessível (apagado ou sem permissão)"
    [ "${state}" = "ACTIVE" ] || die "Projeto '${project}' está em ${state}, não ACTIVE"
    ok "Projeto ${project} ACTIVE"

    gcloud secrets describe "${secret}" --project="${project}" >/dev/null 2>&1 \
        || die "Secret '${secret}' não existe em ${project}. Cria-o antes de deployar."
    ok "Secret ${secret} presente"
}

run_checks() {
    if [ "${SKIP_TESTS}" = "true" ]; then
        warn "Testes saltados (--skip-tests)"
        return
    fi
    log "detekt + testes"
    ( cd "${REPO_ROOT}" && ./gradlew detekt test --quiet )
    ok "Build verde"
}

confirm_prod() {
    if [ "${ASSUME_YES}" = "true" ]; then
        return
    fi
    warn "Vais deployar para PRODUÇÃO (${PROJECT} / ${SERVICE})."
    read -r -p "Escreve 'prod' para confirmar: " answer
    [ "${answer}" = "prod" ] || die "Cancelado"
}

deploy_service() {
    local project="$1" service="$2"
    shift 2

    log "Deploy ${service} → ${project} (${REGION})"
    ( cd "${REPO_ROOT}" && gcloud run deploy "${service}" \
        --source=. \
        --project="${project}" \
        --region="${REGION}" \
        --allow-unauthenticated \
        --memory="${MEMORY}" \
        --cpu="${CPU}" \
        --cpu-boost \
        --port="${PORT}" \
        --concurrency="${CONCURRENCY}" \
        --timeout="${TIMEOUT}" \
        --set-build-env-vars="GOOGLE_RUNTIME_VERSION=${RUNTIME}" \
        "$@" \
        --quiet )
}

# Prints the CertificateProvisioned condition status for a domain mapping.
# Outputs: True | False | Unknown | MISSING
domain_cert_status() {
    local project="$1" domain="$2"
    local raw
    raw="$(gcloud beta run domain-mappings describe --domain="${domain}" \
        --project="${project}" --region="${REGION}" --format=json 2>/dev/null)" || {
        echo "MISSING"
        return
    }
    printf '%s' "${raw}" | python3 -c '
import json, sys
try:
    data = json.load(sys.stdin)
except Exception:
    print("MISSING")
    raise SystemExit
for cond in data.get("status", {}).get("conditions", []):
    if cond.get("type") == "CertificateProvisioned":
        print(cond.get("status", "Unknown"))
        raise SystemExit
print("Unknown")
'
}

# Prints status of the service and its custom domain mapping.
report() {
    local project="$1" service="$2" domain="${3:-}"
    local url revision code

    url="$(gcloud run services describe "${service}" --project="${project}" \
        --region="${REGION}" --format='value(status.url)')"
    revision="$(gcloud run services describe "${service}" --project="${project}" \
        --region="${REGION}" --format='value(status.latestReadyRevisionName)')"

    echo
    ok "Serviço:  ${service}"
    ok "Revisão:  ${revision}"
    ok "URL:      ${url}"

    if [ -n "${domain}" ]; then
        case "$(domain_cert_status "${project}" "${domain}")" in
            True) ok "Domínio:  https://${domain} (certificado ativo)" ;;
            MISSING) warn "Domínio:  https://${domain} — mapping não existe neste projeto" ;;
            *) warn "Domínio:  https://${domain} — certificado ainda a provisionar" ;;
        esac
    fi

    log "Smoke test"
    code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 60 "${url}/bookable-resources/__smoke__" || true)"
    case "${code}" in
        200 | 404) ok "HTTP ${code} — serviço a responder" ;;
        000) warn "Sem resposta (cold start?). Repete: curl ${url}/bookable-resources/x" ;;
        *) warn "HTTP ${code} inesperado — logs: gcloud run services logs read ${service} --project=${project} --region=${REGION}" ;;
    esac

    code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 30 "${url}/v3/api-docs" || true)"
    if [ "${code}" = "404" ]; then
        ok "Swagger desligado"
    else
        warn "Swagger HTTP ${code} — confirma SWAGGER_ENABLED"
    fi
}

parse_flags() {
    SKIP_TESTS="false"
    ASSUME_YES="false"
    for arg in "$@"; do
        case "${arg}" in
            --skip-tests) SKIP_TESTS="true" ;;
            --yes | -y) ASSUME_YES="true" ;;
            -h | --help)
                usage
                exit 0
                ;;
            *) die "Flag desconhecida: ${arg}" ;;
        esac
    done
}
