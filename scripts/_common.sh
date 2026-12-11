#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"

REGION="europe-west1"
ARTIFACT_REPOSITORY="simplebooking"
IMAGE_NAME="simplebooking-backend"
DOCKER=(docker)

log() { printf '\033[0;36m==>\033[0m %s\n' "$*"; }
ok() { printf '\033[0;32m  ✓\033[0m %s\n' "$*"; }
warn() { printf '\033[0;33m  !\033[0m %s\n' "$*" >&2; }
die() {
    printf '\033[0;31m  ✗ %s\033[0m\n' "$*" >&2
    exit 1
}

ensure_tools() {
    command -v gcloud >/dev/null 2>&1 || die "gcloud não encontrado no PATH"
    command -v docker >/dev/null 2>&1 || die "Docker não encontrado no PATH"
    command -v git >/dev/null 2>&1 || die "git não encontrado no PATH"
    command -v curl >/dev/null 2>&1 || die "curl não encontrado no PATH"
    command -v python3 >/dev/null 2>&1 || die "python3 não encontrado no PATH"
}

ensure_firebase_tools() {
    command -v firebase >/dev/null 2>&1 || die "firebase CLI não encontrado no PATH"
    command -v npm >/dev/null 2>&1 || die "npm não encontrado no PATH"
}

ensure_auth() {
    local account
    account="$(gcloud auth list --filter=status:ACTIVE --format='value(account)' 2>/dev/null | head -1)"
    [ -n "${account}" ] || die "Sem sessão gcloud ativa. Corre: gcloud auth login"
    ok "gcloud autenticado como ${account}"
}

ensure_docker_access() {
    if ! docker info >/dev/null 2>&1; then
        command -v sudo >/dev/null 2>&1 || die "Sem acesso ao Docker daemon; configura permissões ou instala sudo"
        sudo -v || die "Não foi possível obter acesso ao Docker daemon"
        sudo docker info >/dev/null 2>&1 || die "Docker daemon não está disponível"
        DOCKER=(sudo docker)
    fi
}

ensure_project_ready() {
    local project="$1"
    shift
    local state secret

    state="$(gcloud projects describe "${project}" --format='value(lifecycleState)' 2>/dev/null)" \
        || die "Projeto '${project}' inacessível (apagado ou sem permissão)"
    [ "${state}" = "ACTIVE" ] || die "Projeto '${project}' está em ${state}, não ACTIVE"
    ok "Projeto ${project} ACTIVE"

    gcloud artifacts repositories describe "${ARTIFACT_REPOSITORY}" \
        --project="${project}" --location="${REGION}" >/dev/null 2>&1 \
        || die "Artifact Registry '${ARTIFACT_REPOSITORY}' não existe em ${project}/${REGION}"
    ok "Artifact Registry presente"

    for secret in "$@"; do
        gcloud secrets describe "${secret}" --project="${project}" >/dev/null 2>&1 \
            || die "Secret '${secret}' não existe em ${project}"
        ok "Secret ${secret} presente"
    done
}

ensure_storage_signing() {
    local project="$1" number sa

    number="$(gcloud projects describe "${project}" --format='value(projectNumber)')"
    sa="${number}-compute@developer.gserviceaccount.com"

    gcloud iam service-accounts add-iam-policy-binding "${sa}" \
        --member="serviceAccount:${sa}" \
        --role="roles/iam.serviceAccountTokenCreator" \
        --project="${project}" --quiet >/dev/null
    ok "Permissão de assinatura de URLs para ${sa}"
}

confirm_prod() {
    if [ "${ASSUME_YES}" = "true" ]; then
        return
    fi
    warn "Vais deployar para PRODUÇÃO (${PROJECT} / ${SERVICE})."
    read -r -p "Escreve 'prod' para confirmar: " answer
    [ "${answer}" = "prod" ] || die "Cancelado"
}

build_push_deploy() {
    local project="$1" service="$2" domain="$3" swagger_enabled="$4"
    local tag image
    shift 4

    tag="$(date -u +%Y%m%d%H%M%S)-$(git -C "${REPO_ROOT}" rev-parse --short HEAD)"
    image="${REGION}-docker.pkg.dev/${project}/${ARTIFACT_REPOSITORY}/${IMAGE_NAME}:${tag}"

    log "Autenticação Docker no Artifact Registry"
    gcloud auth print-access-token \
        | "${DOCKER[@]}" login --username=oauth2accesstoken --password-stdin \
            "https://${REGION}-docker.pkg.dev"

    log "Build da imagem ${image}"
    ( cd "${REPO_ROOT}" && "${DOCKER[@]}" build --platform linux/amd64 \
        --build-arg "SKIP_TESTS=${SKIP_TESTS}" -t "${image}" . )
    "${DOCKER[@]}" push "${image}"
    ok "Imagem enviada"

    log "Deploy ${service} → ${project} (${REGION})"
    gcloud run deploy "${service}" \
        --image="${image}" \
        --project="${project}" \
        --region="${REGION}" \
        --allow-unauthenticated \
        --memory=512Mi \
        --cpu=1 \
        --cpu-boost \
        --port=8080 \
        --concurrency=80 \
        --timeout=300 \
        "$@" \
        --quiet

    report "${project}" "${service}" "${domain}" "${swagger_enabled}"
}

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

report() {
    local project="$1" service="$2" domain="${3:-}" swagger_enabled="${4:-false}"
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
        000) warn "Sem resposta (cold start?). Repete o smoke test mais tarde." ;;
        *) warn "HTTP ${code} inesperado — consulta os logs do serviço Cloud Run." ;;
    esac

    code="$(curl -s -o /dev/null -w '%{http_code}' --max-time 30 "${url}/v3/api-docs" || true)"
    if [ "${swagger_enabled}" = "true" ] && [ "${code}" = "200" ]; then
        ok "Swagger ativo"
    elif [ "${swagger_enabled}" != "true" ] && [ "${code}" = "404" ]; then
        ok "Swagger desligado"
    else
        warn "Swagger HTTP ${code} — confirma SWAGGER_ENABLED"
    fi
}

deploy_functions() {
    local project="$1"

    log "Instalar dependências das functions"
    npm --prefix "${REPO_ROOT}/functions" ci
    ok "Dependências instaladas"

    log "Deploy das functions → ${project}"
    ( cd "${REPO_ROOT}" && firebase deploy --only functions:backend --project "${project}" --non-interactive --force )
    ok "Functions deployed"
}

parse_flags() {
    SKIP_TESTS="false"
    SKIP_FUNCTIONS="false"
    ASSUME_YES="false"
    for arg in "$@"; do
        case "${arg}" in
            --skip-tests) SKIP_TESTS="true" ;;
            --skip-functions) SKIP_FUNCTIONS="true" ;;
            --yes | -y) ASSUME_YES="true" ;;
            -h | --help)
                usage
                exit 0
                ;;
            *) die "Flag desconhecida: ${arg}" ;;
        esac
    done
}
