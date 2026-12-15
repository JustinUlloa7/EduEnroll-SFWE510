# EduEnroll — Cloud-Native Course Enrollment Platform

EduEnroll is a small, university course-project (SFWE 510, Phase 1) cloud-native microservices
system. It is developed by one person, so it is intentionally kept small and understandable.

## Deploy and run with Docker Compose

This is the Phase 1 demo setup. Install and start Docker Desktop, or use Docker Engine
with the Docker Compose plugin. Run the commands from the repository root, where
`docker-compose.yml` lives. The Docker images provide Java and Maven.

### 1. Configure and start the stack

```bash
cp .env.example .env
```

Run the copy command once per checkout. In PowerShell, use
`Copy-Item .env.example .env`. Edit `.env` and set `COURSE_DB_USER`,
`COURSE_DB_PASSWORD`, `ENROLLMENT_DB_USER`, and `ENROLLMENT_DB_PASSWORD` before the
first startup. Leave `SPRING_PROFILES_ACTIVE=dev` for the standard demo.

```bash
docker compose up --build -d
docker compose ps
```

Wait until all five services show `Up (healthy)`.

| Service | Default host port | Quick check |
|---|---:|---|
| Config Server | 8888 | `GET /actuator/health` |
| Course Service | 8081 | `GET /courses` |
| Enrollment Service | 8082 | `GET /enrollments` |
| Course PostgreSQL | 5432 | `course-db` is healthy in Compose |
| Enrollment PostgreSQL | 5433 | `enrollment-db` is healthy in Compose |

### 2. Verify the APIs and run the Postman demo

```bash
curl -fsS http://localhost:8888/actuator/health
curl -fsS http://localhost:8081/actuator/health
curl -fsS http://localhost:8082/actuator/health
curl -fsS http://localhost:8081/actuator/info
curl -fsS http://localhost:8082/actuator/info
```

In PowerShell, use `curl.exe`. Health should report `UP`, and both app info responses
should contain `"environment":"DEVELOPMENT"`. Dev uses `course_dev` and
`enrollment_dev`.

Import the [Phase 1 collection](postman/EduEnroll-Phase1.postman_collection.json) and
[local environment](postman/EduEnroll-Local.postman_environment.json) into Postman.
Select **EduEnroll - Local**, then open **Course Service → Create Course** and
send the prefilled JSON under **Body**. Expect `201 Created` with a course ID.
Follow with **Get All Courses** to see the new record. For a repeatable demo,
run the **Business Rule Tests** folder. It creates its own records and cleans them up.

### 3. Switch profiles or stop the stack

Set `SPRING_PROFILES_ACTIVE=prod` in `.env`, then run the following. If your shell
already exports `SPRING_PROFILES_ACTIVE`, clear it or set it to the same value.

```bash
docker compose up -d
docker compose ps
```

Once healthy, repeat the info checks. Both apps should report `PRODUCTION` and use
`course_prod` and `enrollment_prod`. Both profiles use the same host ports and
separate databases. Set the profile back to `dev` and rerun `docker compose up -d`
to return to the demo.

Use `docker compose down` to stop and remove the containers while preserving the
named database volumes. PostgreSQL initializes credentials and runs the `db-init/`
scripts only when the data directory is empty. Adding `-v` to `down` deletes the
database volumes and their records.

### Troubleshoot startup

- **A container is unhealthy.** Run `docker compose ps -a`, then check
  `docker compose logs --tail=100` for the failing service.
- **A host port is already in use.** Free that port or use a local Compose override.
  For example, save the following as `compose.local.yml` if ports 5432, 8081, and
  8082 are occupied. Keep only the service entries you need.

  ```yaml
  services:
    course-db:
      ports: !override
        - "127.0.0.1:15432:5432"
    course-service:
      ports: !override
        - "127.0.0.1:18081:8081"
    enrollment-service:
      ports: !override
        - "127.0.0.1:18082:8082"
  ```

  Start with `docker compose -f docker-compose.yml -f compose.local.yml up --build -d`.
  Use the same two `-f` flags for subsequent Compose commands. With this example,
  use ports 18081 and 18082 in your health checks and Postman environment.
- **Postman reports `ECONNREFUSED`.** Check that the app is healthy and that the
  selected environment's `courseBaseUrl` and `enrollmentBaseUrl` match the host
  ports shown by `docker compose ps`.

## Phase 1 scope

This step of the project delivers:

- The repository scaffold (monorepo).
- A fully working **Course Service**.
- A fully working **Enrollment Service**, including inter-service REST calls to Course Service.
- A fully working **Config Server** (native filesystem backend, serving `config-repo/`).
- The `config-repo/` files with dev/prod configuration for both services, including a visible
  `app.environment` value (`DEVELOPMENT` / `PRODUCTION`) surfaced via Actuator `/info` and a
  startup log line in each service.

Course Service and Enrollment Service both **require a running Config Server** to start
(`spring.config.import` is configured to fail fast, without `optional:`, if the Config Server is
unreachable — see [Configuration](#configuration)). See
[Deploy and run with Docker Compose](#deploy-and-run-with-docker-compose) for the full stack or
[Running locally with the Config Server](#running-locally-with-the-config-server) for host processes.

Each module can also be built and unit/web-layer tested completely standalone (no external
services needed — tests use an isolated, `optional:`-imported test `application.yml` and H2 / a
self-contained native config directory):

```bash
cd config-server && ./mvnw clean verify
cd ../course-service && ./mvnw clean verify
cd ../enrollment-service && ./mvnw clean verify
```

## Architecture

```
                          Postman
                        /         \
                       v           v
              Course Service   Enrollment Service
                     ^               |
                     |_______________|
                    GET /courses/{courseId}

                     |               |
                     v               v
               Course DB       Enrollment DB
               PostgreSQL       PostgreSQL


                   Config Server
                   /           \
                  v             v
          Course Service   Enrollment Service

                       ^
                 config-repo/
```

Creating an enrollment (`POST /enrollments`) does the following, in order:
1. Receive `POST /enrollments` and validate the request body.
2. Call Course Service's `GET /courses/{courseId}` (via Spring `RestClient`) to confirm the course
   exists — 404 from Course Service maps to a 404 response.
3. If Course Service is unreachable, times out, or returns a 5xx error, respond 503.
4. If the course status is not `OPEN`, respond 409.
5. If the student already has an `ACTIVE` enrollment for that course, respond 409.
6. If the course is full (count of `ACTIVE` enrollments >= capacity), respond 409.
7. Save the enrollment with status `ACTIVE` and the current timestamp, and respond 201.

## Tech stack

| Component | Version |
|---|---|
| Java | 25 LTS |
| Spring Boot | 4.1.1 |
| Spring Framework | 7.0.x (managed by Spring Boot) |
| Spring Cloud | 2025.1.3 (Oakwood) |
| Build tool | Maven (with Maven Wrapper) |
| PostgreSQL | 18 (`postgres:18` image) |
| Container runtime | Docker / Docker Compose |

Jakarta APIs (`jakarta.persistence`, `jakarta.validation`, ...) are used throughout — no
`javax.*` legacy packages.

## Repository structure

```
eduenroll/
├── course-service/        Fully implemented Course Service (port 8081)
├── enrollment-service/    Fully implemented Enrollment Service (port 8082)
├── config-server/         Fully implemented Spring Cloud Config Server (port 8888)
├── config-repo/           Config files served by the Config Server (native filesystem backend)
│   ├── course-service-dev.yml
│   ├── course-service-prod.yml
│   ├── enrollment-service-dev.yml
│   └── enrollment-service-prod.yml
├── db-init/course-db/     SQL run once by the course-db container to create course_prod
├── db-init/enrollment-db/ SQL run once by the enrollment-db container to create enrollment_prod
├── postman/               Unified Phase 1 Postman collection, local environment, and usage guide
├── docker-compose.yml
├── .env.example
└── README.md
```

## Course Service

Independent Spring Boot application, package `com.eduenroll.course`, port `8081`.

Layers: `CourseController -> CourseService -> CourseRepository -> PostgreSQL`. Controllers only
ever see DTOs (`CourseRequest` / `CourseResponse`), never the JPA entity.

`Course` entity: `id`, `courseCode` (unique), `title`, `description`, `instructor`, `capacity`
(>= 1), `status` (`OPEN` / `CLOSED`, stored as a string).

REST API:

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/courses` | 200 | |
| GET | `/courses/{id}` | 200 | 404 |
| POST | `/courses` | 201 (with `Location` header) | 400, 409 (duplicate `courseCode`) |
| PUT | `/courses/{id}` | 200 | 404, 400 |
| DELETE | `/courses/{id}` | 204 | 404 |

Error responses share one JSON shape (via `@RestControllerAdvice`):

```json
{
  "timestamp": "2025-01-01T00:00:00Z",
  "status": 400,
  "error": "Bad Request",
  "message": "Validation failed",
  "fieldErrors": { "capacity": "capacity must be at least 1" }
}
```

## Enrollment Service

Independent Spring Boot application, package `com.eduenroll.enrollment`, port `8082`.

Layers: `EnrollmentController -> EnrollmentService -> EnrollmentRepository -> PostgreSQL`.
Controllers only ever see DTOs (`EnrollmentRequest` / `EnrollmentResponse`), never the JPA entity.
Enrollment Service also talks to Course Service over REST (`CourseClient`, using Spring
`RestClient`) — it has **no** database access to Course Service's database and **no** JPA
relationship to the `Course` entity.

`Enrollment` entity: `id`, `courseId` (plain `Long` column, no `@ManyToOne` — Course belongs to a
different bounded context/microservice), `studentName`, `studentEmail`, `enrollmentDate` (set by
the service on creation, never client-supplied), `status` (`ACTIVE` / `CANCELLED`, stored as a
string).

REST API:

| Method | Path | Success | Errors |
|---|---|---|---|
| GET | `/enrollments` | 200 | |
| GET | `/enrollments/{id}` | 200 | 404 |
| POST | `/enrollments` | 201 (with `Location` header) | 400, 404, 409, 503 |
| PUT | `/enrollments/{id}` | 200 | 404, 400, 409 |
| DELETE | `/enrollments/{id}` | 204 | 404 |

### `POST /enrollments` flow

`EnrollmentService.createEnrollment` runs these steps, in order, and maps failures to the status
codes below:

1. Validate the request body (`@Valid`) — 400 on failure.
2. Call Course Service: `GET {course-service.url}/courses/{courseId}` via `CourseClient`.
3. Course Service returns 404 -> **404** (`CourseNotFoundException`).
4. Course Service is unreachable, times out, or returns 5xx -> **503**
   (`CourseServiceUnavailableException`).
5. Course status is not `OPEN` -> **409** (`CourseNotOpenException`).
6. An `ACTIVE` enrollment already exists for the same `courseId` + `studentEmail` -> **409**
   (`DuplicateEnrollmentException`). Checked with
   `existsByCourseIdAndStudentEmailIgnoreCaseAndStatus`.
7. The course is full — `countByCourseIdAndStatus(courseId, ACTIVE) >= course.capacity` -> **409**
   (`CourseFullException`).
8. Save with `status=ACTIVE` and `enrollmentDate=now()`, respond **201** with a `Location` header.

The duplicate check (step 6) intentionally runs **before** the capacity check (step 7). The
count-then-save sequence is `@Transactional`; a race between two concurrent requests for the last
open seat is an accepted Phase 1 limitation (documented in a code comment in `EnrollmentService`).

Only the fields Enrollment Service needs from Course Service's response are mapped
(`CourseDto`: `id`, `courseCode`, `title`, `capacity`, `status`); unknown JSON properties are
ignored so the DTO stays stable if Course Service's response grows. `status` is kept as a `String`
compared case-insensitively to `"OPEN"`, so an unexpected/future status value never breaks JSON
deserialization.

### `PUT /enrollments/{id}` semantics

`PUT` updates `studentName`, `studentEmail`, and `status` (including cancelling — set
`status: "CANCELLED"` — or reactivating — set `status: "ACTIVE"`). **`courseId` cannot be changed**:
any `courseId` supplied in the request body is ignored, and the enrollment keeps its original
`courseId`. If `status` is omitted, the current status is kept. Reactivating a `CANCELLED`
enrollment back to `ACTIVE` re-runs the duplicate-`ACTIVE` check (excluding the enrollment itself);
re-checking the course with Course Service is not performed on `PUT`.

### `DELETE /enrollments/{id}`

Phase 1 uses a **hard delete** — the row is removed from the database, not soft-cancelled. Use
`PUT .../{id}` with `status: "CANCELLED"` if you want to keep history instead of deleting.

### Design decision: no DB unique constraint for duplicate enrollments

Duplicate `ACTIVE` enrollments are prevented in the **service/repository layer**
(`existsByCourseIdAndStudentEmailIgnoreCaseAndStatus`), not with a permanent unique database
constraint on `(courseId, studentEmail)`. A student may legitimately re-enroll in the same course
after cancelling, which a unique constraint on those two columns alone would forbid. The `courseId`
column still has a plain (non-unique) index for query performance.

Error responses share the same JSON shape as Course Service (via `@RestControllerAdvice`), with
timestamp/status/error/message, and `fieldErrors` for validation failures.

## Configuration

Course Service and Enrollment Service both use the modern Spring Cloud Config client mechanism —
**not** the legacy `bootstrap.yml` approach:

```yaml
spring:
  application:
    name: course-service   # enrollment-service for Enrollment Service
  config:
    import: "configserver:${CONFIG_SERVER_URL:http://localhost:8888}"
  profiles:
    active: ${SPRING_PROFILES_ACTIVE:dev}
```

Because `configserver:` is used **without** `optional:`, each service fails fast at startup if the
Config Server is unreachable. Each service's local `application.yml` intentionally contains
**only** the block above — `server.port`, Actuator exposure, datasource settings, logging levels
and (for Enrollment Service) `course-service.url` all come from the Config Server instead.

The Config Server (`config-server/`, package `com.eduenroll.config`, port `8888`) is a Spring Boot
application annotated `@EnableConfigServer`, using the **native filesystem backend**:

```yaml
spring:
  profiles:
    active: native
  cloud:
    config:
      server:
        native:
          search-locations: ${CONFIG_REPO_PATH:file:../config-repo}
```

`config-repo/` holds the profile-specific files (`course-service-dev.yml`,
`course-service-prod.yml`, `enrollment-service-dev.yml`, `enrollment-service-prod.yml`), each
served at `GET http://localhost:8888/{application}/{profile}` (for example
`/course-service/dev`). Each file sets:

- `app.environment: DEVELOPMENT` (dev) or `PRODUCTION` (prod), surfaced back to each service via
  `info.app.environment` (visible at `GET /actuator/info`) and via a startup log line
  (`StartupInfoLogger`, an `ApplicationReadyEvent` listener) that also prints the active profile
  and the datasource URL (never the password).
- `server.port` (`8081` for Course Service, `8082` for Enrollment Service).
- `spring.datasource.url` using overridable placeholders, e.g.
  `jdbc:postgresql://${DB_HOST:course-db}:${DB_PORT:5432}/course_dev`, so the same config works
  both inside Docker (`course-db` / `enrollment-db` container hostnames) and for a service run
  directly on the host (`DB_HOST=localhost`).
- `spring.datasource.username: ${DB_USER}` / `password: ${DB_PASSWORD}` — generic names, filled in
  by whichever environment starts the service (Docker Compose maps its own
  `COURSE_DB_USER`/`ENROLLMENT_DB_USER` .env values to these; a locally run service sets `DB_USER`
  / `DB_PASSWORD` directly). No real credentials are committed.
- JPA/Hibernate settings (`ddl-auto: update` for both dev and prod in Phase 1 — see the "prod
  `ddl-auto`" note below).
- Logging levels that are visibly different between profiles: dev = `root: INFO`,
  `com.eduenroll.<service>: DEBUG`; prod = `root: WARN`, `com.eduenroll: INFO`.
- Actuator exposure (`health,info`).
- (Enrollment Service only) `course-service.url: ${COURSE_SERVICE_URL:http://course-service:8081}`
  plus `course-service.connect-timeout` / `course-service.read-timeout`, consumed by
  `RestClientConfig` / `CourseClient` — no Java code hard-codes the Course Service URL.

Switching to a **Git backend** later is intentionally a small, isolated change limited to the
Config Server's own properties — client services are unaffected because they only ever talk to
the Config Server's HTTP API. A commented example is included directly in
`config-server/src/main/resources/application.yml`:

```yaml
# git:
#   uri: https://github.com/JustinUlloa7/eduenroll-config-repo.git
#   default-label: main
#   search-paths: "."
#   clone-on-start: true
```

`course-service-prod.yml` and `enrollment-service-prod.yml` currently use
`spring.jpa.hibernate.ddl-auto: update` instead of the theoretically "correct" `validate`. Phase 1
has no schema migration tool (Flyway/Liquibase), so `validate` would require the schema to already
exist and would make a fresh `docker compose up --build` demo fail. This is documented as a comment
in both files and should be revisited once a migration tool is introduced.

Database credentials are never committed. Docker Compose fills in `${COURSE_DB_USER}` /
`${COURSE_DB_PASSWORD}` and `${ENROLLMENT_DB_USER}` / `${ENROLLMENT_DB_PASSWORD}` from `.env` (see
`.env.example`), and maps them to the generic `DB_USER` / `DB_PASSWORD` environment variables that
`config-repo/*.yml` expects for each service's container. Course Service and Enrollment Service
use separate PostgreSQL instances. The Course instance holds `course_dev` and `course_prod`,
and the Enrollment instance holds `enrollment_dev` and `enrollment_prod`.

## Running locally with the Config Server

These are the exact steps (and the exact commands) to run the whole Phase 1 system as separate
local processes — Config Server, then both services — against local PostgreSQL databases. Commands
are given for both macOS/Linux (bash/zsh) and Windows PowerShell where they differ.

### 1. Start local PostgreSQL databases

The `course-db` / `enrollment-db` containers must publish their ports to localhost for services
run directly on the host to reach them (already configured in `docker-compose.yml` as
`5432:5432` and `5433:5432` — add those `ports` mappings yourself if you are on an older copy of
the file that is missing them).

macOS/Linux and Windows PowerShell (same Docker Compose command on both):

```bash
cp .env.example .env   # fill in real values; only needed once
docker compose up -d course-db enrollment-db
```

Then export the environment variables each service needs for a **local** (non-Docker) run:

| Variable | Meaning | Example (course-service) | Example (enrollment-service) |
|---|---|---|---|
| `DB_HOST` | Datasource host | `localhost` | `localhost` |
| `DB_PORT` | Datasource port | `5432` | `5433` |
| `DB_USER` | Datasource username | `course_user` | `enrollment_user` |
| `DB_PASSWORD` | Datasource password | (value from `.env`) | (value from `.env`) |
| `COURSE_SERVICE_URL` | Enrollment Service's view of Course Service | n/a | `http://localhost:8081` |

macOS/Linux (bash/zsh):

```bash
export DB_HOST=localhost DB_PORT=5432 DB_USER=course_user DB_PASSWORD=change-me
```

Windows PowerShell:

```powershell
$env:DB_HOST="localhost"; $env:DB_PORT="5432"; $env:DB_USER="course_user"; $env:DB_PASSWORD="change-me"
```

### 2. Start the Config Server

```bash
cd config-server
./mvnw spring-boot:run
```

(PowerShell: same command — `cd config-server; ./mvnw spring-boot:run`.)

### 3. Verify the four config endpoints

```bash
curl http://localhost:8888/course-service/dev
curl http://localhost:8888/course-service/prod
curl http://localhost:8888/enrollment-service/dev
curl http://localhost:8888/enrollment-service/prod
```

(PowerShell: `curl` is aliased to `Invoke-WebRequest`; use `curl.exe` instead, or
`Invoke-RestMethod http://localhost:8888/course-service/dev`.)

Look for, in each response's `propertySources[0].source`:
- `app.environment`: `"DEVELOPMENT"` for the `/dev` endpoints, `"PRODUCTION"` for `/prod`.
- `spring.datasource.url`: `course_dev`/`course_prod` or `enrollment_dev`/`enrollment_prod`.
- `logging.level.root`: `"INFO"` for dev, `"WARN"` for prod.

### 4. Run Course Service — dev, then prod

macOS/Linux:

```bash
cd course-service
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
# Ctrl+C, then:
SPRING_PROFILES_ACTIVE=prod ./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
cd course-service
$env:SPRING_PROFILES_ACTIVE="dev"; ./mvnw spring-boot:run
# Ctrl+C, then:
$env:SPRING_PROFILES_ACTIVE="prod"; ./mvnw spring-boot:run
```

See the difference via:
- The startup log line: `Course Service started. app.environment=DEVELOPMENT, active
  profiles=dev, datasource=...` (or `PRODUCTION`/`prod`).
- `curl http://localhost:8081/actuator/info` -> `{"app":{"environment":"DEVELOPMENT"}}` (or
  `PRODUCTION`).
- `curl http://localhost:8081/actuator/health` -> `{"status":"UP", ...}` in both profiles.

### 5. Run Enrollment Service — dev, then prod

macOS/Linux:

```bash
export DB_HOST=localhost DB_PORT=5433 DB_USER=enrollment_user DB_PASSWORD=change-me
export COURSE_SERVICE_URL=http://localhost:8081
cd enrollment-service
SPRING_PROFILES_ACTIVE=dev ./mvnw spring-boot:run
# Ctrl+C, then:
SPRING_PROFILES_ACTIVE=prod ./mvnw spring-boot:run
```

Windows PowerShell:

```powershell
$env:DB_HOST="localhost"; $env:DB_PORT="5433"; $env:DB_USER="enrollment_user"; $env:DB_PASSWORD="change-me"
$env:COURSE_SERVICE_URL="http://localhost:8081"
cd enrollment-service
$env:SPRING_PROFILES_ACTIVE="dev"; ./mvnw spring-boot:run
# Ctrl+C, then:
$env:SPRING_PROFILES_ACTIVE="prod"; ./mvnw spring-boot:run
```

Same verification as Course Service, on port `8082`: startup log line, `/actuator/info`,
`/actuator/health`.

### 6. Verify both REST APIs still work

```bash
# Create a course
curl -X POST http://localhost:8081/courses -H "Content-Type: application/json" -d '{"courseCode":"SFWE-510","title":"Cloud Native Software Development","description":"Cloud-native systems and microservices","instructor":"Tomas Cerny","capacity":30,"status":"OPEN"}'

# List courses
curl http://localhost:8081/courses

# Create an enrollment (use the course id returned above, e.g. 1)
curl -X POST http://localhost:8082/enrollments -H "Content-Type: application/json" -d '{"courseId":1,"studentName":"Alice","studentEmail":"alice@example.com"}'

# List enrollments
curl http://localhost:8082/enrollments

# Duplicate enrollment for the same course + email -> 409
curl -i -X POST http://localhost:8082/enrollments -H "Content-Type: application/json" -d '{"courseId":1,"studentName":"Alice","studentEmail":"alice@example.com"}'

# Non-existent course -> 404
curl -i -X POST http://localhost:8082/enrollments -H "Content-Type: application/json" -d '{"courseId":999,"studentName":"Bob","studentEmail":"bob@example.com"}'
```

(PowerShell: prefix each with `curl.exe` instead of `curl`, or use `Invoke-RestMethod` /
`Invoke-WebRequest` with `-Method Post -ContentType "application/json" -Body '...'`.)

### 7. DEV vs PROD at a glance

| | DEV | PROD |
|---|---|---|
| `app.environment` (`/actuator/info`) | `DEVELOPMENT` | `PRODUCTION` |
| `logging.level.root` | `INFO` | `WARN` |
| `logging.level.com.eduenroll.<service>` / `com.eduenroll` | `DEBUG` | `INFO` |
| `spring.jpa.show-sql` | `true` | `false` |
| Course DB | `course_dev` | `course_prod` |
| Enrollment DB | `enrollment_dev` | `enrollment_prod` |

### 8. Switching to a Git backend later

Point `config-server`'s own `spring.cloud.config.server.git.uri` at a Git repository containing the
same four YAML files (instead of `spring.cloud.config.server.native.search-locations`), and switch
`spring.profiles.active` away from `native` (or set both native and git properties and control the
active backend with a profile). No changes are needed in Course Service or Enrollment Service —
they only ever call the Config Server's HTTP API.

## Postman

- [`postman/EduEnroll-Phase1.postman_collection.json`](postman/EduEnroll-Phase1.postman_collection.json)
  — the unified collection for Course Service, Enrollment Service, and repeatable business-rule tests.
- [`postman/EduEnroll-Local.postman_environment.json`](postman/EduEnroll-Local.postman_environment.json)
  — local base URLs for ports 8081 and 8082.
- [`postman/README.md`](postman/README.md) — import, run, workspace sharing, export, and presentation
  instructions.

## Not included yet

Eureka / service discovery, API Gateway, Kafka, Keycloak, Circuit Breaker, Kubernetes, and a
frontend/UI are intentionally **not** part of this project. They may be introduced in later course
phases, but are out of scope here.
