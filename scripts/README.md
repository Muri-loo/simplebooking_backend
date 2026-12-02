# Scripts de deploy

Deploy do backend Spring Boot (Cloud Run) para os dois ambientes.

| Script | Ambiente | Projeto | Serviço | Domínio |
|---|---|---|---|---|
| `deploy-ts.sh` | Teste | `simplebooking-ts-db563` | `simplebooking-backend-ts` | `ts.api.simplebooking.pt` |
| `deploy-prod.sh` | Produção | `barbershopbooking-ff17d` | `simplebookin-backend` | `api.simplebooking.pt` |

Ambos correm em `europe-west1`, com 1 vCPU / 512Mi, `--cpu-boost`, build via Buildpacks (sem Dockerfile).

## Uso

```bash
./scripts/deploy-ts.sh              # pede confirmação? não — ts não pede
./scripts/deploy-prod.sh            # pede para escrever 'prod'
./scripts/deploy-prod.sh --yes      # sem confirmação (CI)
./scripts/deploy-ts.sh --skip-tests # salta detekt/test
```

O deploy faz, por ordem:

1. Verifica `gcloud`, `curl`, `gradlew` e sessão ativa
2. Garante um `JAVA_HOME` válido (usa `~/.sdkman/candidates/java/current` se não estiver definido)
3. Confirma que o projeto está `ACTIVE` e que o secret `TURNSTILE_SECRET_KEY` existe
4. Corre `./gradlew detekt test` (saltável com `--skip-tests`)
5. Deploya e mostra revisão, URL, estado do certificado e smoke test

## Variáveis de ambiente opcionais

| Variável | Efeito |
|---|---|
| `CORS_ALLOWED_ORIGINS` | Só em prod. Se definida, é aplicada; se não, usam-se os defaults de `application.properties` |
| `SWAGGER_ENABLED` | Só em ts. Default `false`. Põe `true` para expor Swagger no ambiente de teste |

Exemplo:

```bash
SWAGGER_ENABLED=true ./scripts/deploy-ts.sh
CORS_ALLOWED_ORIGINS="https://simplebooking.pt,https://www.simplebooking.pt" ./scripts/deploy-prod.sh
```

## Swagger

Desligado por omissão em ambos os ambientes (`springdoc.*.enabled=${SWAGGER_ENABLED:false}`).
Em prod deve ficar sempre desligado — o script avisa se `/v3/api-docs` não devolver 404.

## Pré-requisitos por projeto

Se estiveres a montar um projeto novo do zero:

```bash
PROJECT=o-teu-projeto

# APIs
gcloud services enable firestore.googleapis.com run.googleapis.com \
  cloudbuild.googleapis.com artifactregistry.googleapis.com \
  secretmanager.googleapis.com --project=$PROJECT

# Firestore (a região não pode ser mudada depois)
gcloud firestore databases create --location=europe-west1 --project=$PROJECT

# Índices compostos (obrigatório — sem eles os endpoints dão 500)
firebase deploy --only firestore:indexes --project=$PROJECT

# Secret do Turnstile
gcloud secrets create TURNSTILE_SECRET_KEY --data-file=- --project=$PROJECT <<< "0xCHAVE"
gcloud secrets add-iam-policy-binding TURNSTILE_SECRET_KEY \
  --member="serviceAccount:$(gcloud projects describe $PROJECT --format='value(projectNumber)')-compute@developer.gserviceaccount.com" \
  --role="roles/secretmanager.secretAccessor" --project=$PROJECT
```

Depois adiciona o project ID ao `FirebaseConfig.TEST_PROJECT_IDS` se for um ambiente de teste —
caso contrário a aplicação recusa arrancar com `environmentLabel == UNKNOWN`.
