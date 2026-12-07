#!/usr/bin/env bash
set -euo pipefail

SCRIPT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
REPO_ROOT="$(cd "${SCRIPT_DIR}/.." && pwd)"
IMAGE="${DOCKER_IMAGE:-simplebooking-backend:latest}"
ENV_FILE="${REPO_ROOT}/.env"
ADC_FILE="${HOME}/.config/gcloud/application_default_credentials.json"
DOCKER=(docker)

command -v docker >/dev/null 2>&1 || {
    echo "Docker não encontrado no PATH" >&2
    exit 1
}

[ -f "${ENV_FILE}" ] || {
    echo "Ficheiro .env não encontrado. Cria-o a partir de .env.example." >&2
    exit 1
}

[ -r "${ADC_FILE}" ] || {
    echo "Credenciais ADC não encontradas em ${ADC_FILE}." >&2
    echo "Cria-as com: gcloud auth application-default login" >&2
    exit 1
}

if ! docker info >/dev/null 2>&1; then
    command -v sudo >/dev/null 2>&1 || {
        echo "Sem acesso ao Docker daemon; configura permissões ou instala sudo." >&2
        exit 1
    }
    sudo -v
    sudo docker info >/dev/null
    DOCKER=(sudo docker)
fi

exec "${DOCKER[@]}" run --rm --name simplebooking-backend \
    --user "$(id -u):$(id -g)" \
    -p 8080:8080 \
    --env-file "${ENV_FILE}" \
    -e GOOGLE_APPLICATION_CREDENTIALS=/var/secrets/google/adc.json \
    -v "${ADC_FILE}:/var/secrets/google/adc.json:ro" \
    "${IMAGE}"
