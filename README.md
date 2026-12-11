# SimpleBooking Backend

Kotlin/Spring Boot backend for managing bookings, bookable resources, and service catalogs.
For local setup, Firebase configuration, logging, and CORS details, see [HELP.md](HELP.md).

## Deployment

Deploy to Cloud Run using a Docker-built image: see [DEPLOYMENT.md](DEPLOYMENT.md).

## Redis

`GET /business/{slug}` responses are cached in Redis using Spring Cache, with explicit eviction on
writes and a 24-hour TTL as a safety net. Redis defaults to a local server: `REDIS_HOST=localhost`,
`REDIS_PORT=6379`, `REDIS_DATABASE=0`, no username/password, and TLS disabled. Override these in
`.env` when needed (set `REDIS_CONNECTION_USES_SSL=true` for TLS); see [.env.example](.env.example).

With a local Redis running (`docker run --rm -p 6379:6379 redis:7`), verify entries are stored
locally with `redis-cli KEYS '*'`.

## How the Project Works

The application follows a layered request flow:

```text
HTTP request
    ↓
Controller   (controller/)
    ↓
Service      (service/)
    ↓
Repository   (repository/)
    ↓
Firestore
    ↑
Response travels back up the same layers
```

### Layers

#### Controller (`controller/`)

- Exposes the REST endpoints and maps HTTP verbs/paths to handler methods.
- Reads path variables, query parameters, headers, and request bodies.
- Authenticates requests through `FirebaseTokenService` when required.
- Works only with request/response DTOs; never touches Firestore directly.
- Returns `ResponseEntity` with the response DTO and the appropriate status code.

#### Service (`service/`)

- Holds the business logic and validation (blank IDs, ownership, permissions, etc.).
- Orchestrates one or more repositories and translates their results into BOs or response DTOs.
- Throws domain exceptions (`error/`) instead of HTTP-specific errors; `GlobalExceptionHandler`
  maps them to status codes.
- Stays independent of the HTTP layer.

#### Repository (`repository/`)

- Owns all Firestore access: collections, queries, transactions, and document shapes.
- Uses Firestore mappers (`mapper/firestore/`) to convert documents to and from BOs.
- Returns BOs or domain results; never returns HTTP DTOs.

### Example: reading the service catalog

1. `ServiceCatalogController` receives `GET /service-catalog/{businessId}`.
2. It delegates to `ServiceCatalogService.getServiceCatalogByBusinessId(...)`.
3. The service validates the ID and calls `ServiceCatalogRepository.findByBusinessId(...)`.
4. The repository queries Firestore and maps the documents with `ServiceItemMapper` into `ServiceItem` BOs.
5. The service converts the BOs into `ServiceCatalogResponse` DTOs (via the DTO mapper).
6. The controller returns the DTO list as JSON.

### Example: creating a service

1. `ServiceCatalogController` receives `POST /service-catalog/create` with a bearer token and a
   `CreateServiceRequest` (`name`, `price`, `durationMinutes`, optional `color`).
2. It delegates to `ServiceCatalogService.createService(...)`, which validates the payload, verifies
   the admin role and business ownership, and builds a `ServiceItem` with a generated ID.
3. The service reads the current catalog, appends the new `ServiceItem`, and persists it through
   `ServiceCatalogRepository.createServiceCatalog(...)` when this is the first service or
   `ServiceCatalogRepository.updateServiceCatalog(...)` when the catalog already exists.
4. The controller returns `201 Created` with an empty body.

### Cross-cutting concerns

- **Error handling:** `error/GlobalExceptionHandler` is a `@RestControllerAdvice` that converts
  business exceptions into a consistent `ApiError` body and HTTP status.
- **Configuration:** `config/` holds Firebase setup, Firestore field/collection constants,
  CORS, structured logging, and the trace-ID filter.
- **Authentication:** `FirebaseTokenService` verifies ID tokens and business ownership.

### Where to add code

| Change | Location |
|---|---|
| New endpoint | `controller/` |
| New business rule or validation | `service/` |
| New Firestore query or transaction | `repository/` |
| New Firestore field mapping | `mapper/firestore/` |
| New API field or endpoint contract | `models/dto/` + `mapper/dto/` |
| New internal model | `models/bo/` |

## Model & Mapper Architecture

This project separates internal business models, API DTOs and Firestore data structures to keep responsibilities clear and avoid coupling the API to the database.

### Package Structure

```text
pt.simplebooking/
├── mapper/
│   ├── firestore/
│   │   ├── BookableResourceMapper.kt
│   │   └── ServiceItemMapper.kt
│   │
│   └── dto/
│       └── ServiceCatalogMapper.kt
│
└── models/
    ├── bo/
    │   ├── BookableResource.kt
    │   ├── ServiceCatalog.kt
    │   ├── ServiceItem.kt
    │   ├── TimeSlot.kt
    │   └── WeeklySchedule.kt
    │
    └── dto/
        ├── request/        # request DTOs, when needed
        └── response/
            ├── BookableResourceResponse.kt
            └── ServiceCatalogResponse.kt
```

### Models

#### BO (Business Object)

Internal representation of application data.

- Used by services and business logic.
- Independent of API request/response structures.
- Represents the data the application works with.

Location: `models/bo/`

#### DTO (Data Transfer Object)

Represents the API contract.

- **Request DTO:** Data received from the frontend.
- **Response DTO:** Data returned to the frontend.
- Should expose only the fields required by the API.
- Should not expose internal implementation details.

Locations:
- `models/dto/request/`
- `models/dto/response/`

### Mappers

Mappers handle conversions between different representations of data.

#### Firestore Mapper

Location: `mapper/firestore/`

Responsible for converting between Firestore documents/data and internal BOs.

| Method | Conversion |
|---|---|
| `fromMap()` | Firestore Map → BO |
| `fromRaw()` | Raw Firestore data → BO collection |
| `toMap()` | BO → Firestore Map |

These mappers handle Firestore-specific field names and serialization.

#### DTO Mapper

Location: `mapper/dto/`

Responsible for converting between internal BOs and API DTOs.

| Method | Conversion |
|---|---|
| `toResponse()` | BO → Response DTO |
| `toBO()` | Request DTO → BO |

MapStruct is used to generate mapper implementations at compile time, reducing manual mapping code.

> The current DTO mapper exposes `toDTO(ServiceItem): ServiceCatalogResponse`. `toResponse` and `toBO` are the intended naming convention for future DTO mappers.

### Data Flow

#### Reading data

```text
Firestore
    ↓
Firestore Mapper
    ↓
BO
    ↓
Service / Business Logic
    ↓
DTO Mapper
    ↓
Response DTO
    ↓
Controller
    ↓
Frontend
```

#### Writing data

```text
Frontend
    ↓
Controller
    ↓
Request DTO
    ↓
DTO Mapper
    ↓
BO
    ↓
Service / Business Logic
    ↓
Firestore Mapper
    ↓
Firestore
```

### Architecture Rules

1. Controllers work with request and response DTOs, not Firestore maps.
2. Services use BOs for internal business logic.
3. Firestore mappers handle database serialization and deserialization.
4. DTO mappers handle API model conversions.
5. BOs should not depend on API DTOs or Firestore-specific structures.
6. Request and response DTOs should represent the API contract, not the database schema.
7. Only introduce mappings when a conversion is actually needed.

**Core principle:** Keep the database structure, internal business representation and external API contract independent of one another.
